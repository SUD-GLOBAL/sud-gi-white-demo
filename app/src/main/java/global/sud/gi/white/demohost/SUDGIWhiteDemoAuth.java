package global.sud.gi.white.demohost;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import global.sud.features.whitedemo.SUDWhiteDemoEntry;
import global.sud.features.whitedemo.SUDWhiteDemoHost.SUDWhiteDemoAccount;
import global.sud.gi.white.api.callback.SUDGIWhiteLoginResult;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import okhttp3.Call;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONException;
import org.json.JSONObject;

/** 仅示例宿主使用的取码实现。正式接入应替换为宿主自己的授权服务。 */
final class SUDGIWhiteDemoAuth {
    private static final String CODE_PATH = "/account/v1/code";
    private static final String INSTALLATION = "white_demo_installation";
    private static final String AUTHORIZATION = "Authorization";
    private static final String CLIENT_ID = "client_id";
    private static final String CODE = "code";
    private static final String DATA = "data";
    private static final String EXPIRES = "expires_in";
    private static final MediaType jsonMediaType = MediaType.get("application/json; charset=utf-8");
    private static final int TIMEOUT_SECONDS = 15;
    private static final int MAX_CODE_LENGTH = 8_192;
    private static final int MAX_RESPONSE_BYTES = 64 * 1024;
    private static final OkHttpClient client = new OkHttpClient.Builder()
        .callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .build();
    private static final Executor requests = Executors.newSingleThreadExecutor();
    private final Executor worker;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Context application;
    private final String endpoint;
    private final String clientId;
    private SUDWhiteDemoAccount account = SUDWhiteDemoAccount.A;
    private Runnable changed;
    private Attempt pending;
    private String codeFailure;

    SUDGIWhiteDemoAuth(Context context, String endpoint, String clientId) {
        this(context, endpoint, clientId, requests);
    }

    SUDGIWhiteDemoAuth(Context context, String endpoint, String clientId, Executor worker) {
        this.worker = worker;
        application = context.getApplicationContext();
        this.endpoint = endpoint;
        this.clientId = clientId;
    }

    SUDWhiteDemoAccount account() {
        return account;
    }

    AutoCloseable observe(Runnable listener, boolean bindInitialAccount) {
        // 完整版空码初始化默认使用内置账号。示例接管账号时先同步当前选择（含退出），
        // 使旧的内置会话失效。预加载不取码，首次打开游戏时才在 onLoginRequired 中授权。
        if (bindInitialAccount) {
            listener.run();
        }
        changed = listener;
        return () -> {
            if (changed == listener) {
                changed = null;
                cancel();
            }
        };
    }

    void select(SUDWhiteDemoAccount next) {
        if (account == next) {
            return;
        }
        account = next;
        codeFailure = null;
        cancel();
        if (changed != null) {
            changed.run();
        }
        SUDWhiteDemoEntry.record("ACCOUNT · " + next.name());
    }

    String codeFailure() {
        return codeFailure;
    }

    void authorize(Activity activity, SUDGIWhiteLoginResult result) {
        codeFailure = null;
        cancel();
        if (account == SUDWhiteDemoAccount.SIGNED_OUT || changed == null) {
            SUDWhiteDemoEntry.record("AUTH · SIGNED_OUT");
            result.onCancel();
            return;
        }
        pending = new Attempt(activity, account, result);
        SUDWhiteDemoEntry.record("AUTH · REQUEST");
        worker.execute(pending);
    }

    void detach(Activity activity) {
        if (pending != null && pending.source.get() == activity) {
            cancel();
        }
    }

    private void cancel() {
        Attempt previous = pending;
        pending = null;
        if (previous != null) {
            previous.cancel();
        }
    }

    // 仅保存随机安装标识。A、B 和不同安装各自对应不同的模拟身份。
    private String identity(SUDWhiteDemoAccount selected) throws IOException {
        SharedPreferences preferences = application.getSharedPreferences(INSTALLATION, Context.MODE_PRIVATE);
        String installation = preferences.getString(INSTALLATION, null);
        if (installation == null || installation.isEmpty()) {
            installation = UUID.randomUUID().toString();
            if (!preferences.edit().putString(INSTALLATION, installation).commit()) {
                throw new IOException("Demo identity unavailable");
            }
        }
        return installation + "." + selected.name();
    }

    private final class Attempt implements Runnable {
        private final WeakReference<Activity> source;
        private final SUDWhiteDemoAccount selected;
        private final SUDGIWhiteLoginResult result;
        private volatile boolean cancelled;
        private volatile Call call;

        Attempt(Activity activity, SUDWhiteDemoAccount selected, SUDGIWhiteLoginResult result) {
            source = new WeakReference<>(activity);
            this.selected = selected;
            this.result = result;
        }

        @Override
        public void run() {
            if (cancelled) {
                return;
            }
            try {
                String body = new JSONObject().put(CLIENT_ID, clientId).toString();
                Request request = new Request.Builder()
                    .url(endpoint + CODE_PATH)
                    .header(AUTHORIZATION, "Bearer " + identity(selected))
                    .post(RequestBody.create(body, jsonMediaType))
                    .build();
                call = client.newCall(request);
                if (cancelled) {
                    call.cancel();
                    return;
                }
                long started = SystemClock.elapsedRealtime();
                try (Response response = call.execute()) {
                    ResponseBody responseBody = response.body();
                    if (!response.isSuccessful() || responseBody == null) {
                        finish(null, 0, "HTTP " + response.code());
                        return;
                    }
                    if (responseBody.source().request(MAX_RESPONSE_BYTES + 1L)) {
                        finish(null, 0, "PROTOCOL");
                        return;
                    }
                    JSONObject reply = new JSONObject(responseBody.string());
                    Object status = reply.get(CODE);
                    if (!(status instanceof Integer) || (Integer) status != 0) {
                        finish(null, 0, status instanceof Integer ? "BUSINESS " + status : "PROTOCOL");
                        return;
                    }
                    JSONObject data = reply.getJSONObject(DATA);
                    Object code = data.get(CODE);
                    Object seconds = data.get(EXPIRES);
                    if (!(code instanceof String) || ((String) code).trim().isEmpty()
                        || ((String) code).length() > MAX_CODE_LENGTH || !(seconds instanceof Integer)
                        || (Integer) seconds <= 0) {
                        finish(null, 0, "PROTOCOL");
                        return;
                    }
                    finish((String) code, started + TimeUnit.SECONDS.toMillis((Integer) seconds), null);
                }
            } catch (JSONException failure) {
                finish(null, 0, "PROTOCOL");
            } catch (IOException | RuntimeException failure) {
                finish(null, 0, "UNAVAILABLE");
            }
        }

        void cancel() {
            cancelled = true;
            Call current = call;
            if (current != null) {
                current.cancel();
            }
            result.onCancel();
        }

        private void finish(String code, long deadline, String failure) {
            main.post(() -> {
                if (pending != this || selected != account || cancelled) {
                    return;
                }
                pending = null;
                Activity activity = source.get();
                if (activity == null || activity.isDestroyed() || activity.isFinishing()) {
                    result.onCancel();
                } else if (code == null || SystemClock.elapsedRealtime() >= deadline) {
                    codeFailure = failure == null ? "EXPIRED" : failure;
                    SUDWhiteDemoEntry.record("AUTH · " + codeFailure);
                    result.onFailure();
                } else {
                    SUDWhiteDemoEntry.record("AUTH · SUBMITTED");
                    result.onSuccess(code);
                }
            });
        }
    }
}
