package global.sud.gi.white.demohost;

import android.app.Activity;
import android.app.Application;
import android.net.Uri;
import android.view.View;
import global.sud.features.whitedemo.SUDWhiteDemoEntry;
import global.sud.features.whitedemo.SUDWhiteDemoHost;
import global.sud.gi.white.api.SUDGIWhite;
import global.sud.gi.white.api.SUDGIWhiteGameView;
import global.sud.gi.white.api.callback.SUDGIWhiteHostCallback;
import global.sud.gi.white.api.callback.SUDGIWhiteLoginResult;
import global.sud.gi.white.api.config.SUDGIWhiteConfig;
import global.sud.gi.white.api.model.SUDGIWhiteError;
import global.sud.gi.white.api.model.SUDGIWhiteGameState;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 只通过白标公开接口接入。宿主和 SDK 交付物各自拥有独立的生命周期。 */
public final class SUDGIWhiteDemoHost implements SUDWhiteDemoHost {
    private static final String GAME_ID = "appId";
    private static final String REQUEST_ID = "requestId";
    private static final int MAX_ACTIVE_RECORDS = 64;
    private static final String APP_LINK_ORIGIN = "https://app.sud.link/";
    private static SUDGIWhiteDemoHost installed;
    private final String example;
    private final String deepPrefix;
    private final String appPrefix;
    private final String clientId;
    private final boolean external;
    private final boolean channelVerifiesIdentity;
    private final boolean bindInitialAccount;
    private final SUDGIWhiteDemoAuth auth;
    private final Map<String, SUDGIWhiteDemoMonitor> records = new LinkedHashMap<>();
    private boolean monitoring;
    private int sequence;

    private SUDGIWhiteDemoHost(Application application, String endpoint, String channel, String gameId,
        String clientId, boolean external, boolean channelVerifiesIdentity, boolean bindInitialAccount) {
        this.clientId = clientId;
        this.external = external;
        this.channelVerifiesIdentity = channelVerifiesIdentity;
        this.bindInitialAccount = bindInitialAccount;
        deepPrefix = channel + "://white/";
        appPrefix = APP_LINK_ORIGIN + channel + "/white/";
        example = deepPrefix + Uri.encode(gameId);
        String activeClient = clientId == null ? SUDGIWhiteConfig.defaults().getOauthClientId() : clientId;
        auth = new SUDGIWhiteDemoAuth(application, endpoint, activeClient);
    }

    public static void install(Application application, String endpoint, String channel, String gameId,
        String clientId, boolean external, boolean channelVerifiesIdentity, boolean bindInitialAccount) {
        installed = new SUDGIWhiteDemoHost(application, endpoint, channel, gameId, clientId, external,
            channelVerifiesIdentity, bindInitialAccount);
        SUDWhiteDemoEntry.install(installed);
    }

    @Override
    public void initialize(boolean embedded, boolean monitoring, boolean performance) {
        this.monitoring = monitoring;
        if (!embedded && !monitoring && !performance && clientId == null && !channelVerifiesIdentity) {
            SUDGIWhite.initialize(null, SUDGIWhiteDemoCallback.class);
            return;
        }
        SUDGIWhiteConfig.SUDGIWhiteConfigBuilder config = SUDGIWhiteConfig.builder()
            .setHostViewRenderMode(embedded)
            .setGameMonitoringEnabled(monitoring)
            .setPerformanceMonitoringEnabled(performance);
        if (clientId != null) {
            config.setOauthClientId(clientId);
        }
        if (channelVerifiesIdentity) {
            config.setRequireIdentityVerification(false);
        }
        SUDGIWhite.initialize(null, config.build(), SUDGIWhiteDemoCallback.class);
    }

    @Override
    public String exampleLink() {
        return example;
    }

    @Override
    public boolean acceptsExternalLink(Uri uri) {
        // 显式 Intent 可以绕开 Manifest 过滤器。这里只筛渠道，动作与参数统一交给 route 校验。
        String value = uri.toString();
        return external && (value.startsWith(deepPrefix) || value.startsWith(appPrefix));
    }

    @Override
    public SUDWhiteDemoAccount account() {
        return auth.account();
    }

    @Override
    public void select(SUDWhiteDemoAccount account) {
        if (account != auth.account()) {
            clearRecords();
            auth.select(account);
        }
    }

    @Override
    public void detach(Activity activity) {
        auth.detach(activity);
    }

    @Override
    public void stop() {
        clearRecords();
        SUDGIWhite.uninitialize();
    }

    private void clearRecords() {
        SUDWhiteDemoEntry.resetRecords();
        for (SUDGIWhiteDemoMonitor record : records.values()) {
            record.detach();
        }
        records.clear();
    }

    @Override
    public void prefetch(List<String> ids) {
        SUDGIWhite.prefetchGame(ids);
    }

    @Override
    public void prefetch(String ids) {
        SUDGIWhite.prefetchGame(ids);
    }

    @Override
    public String open(Activity activity, Uri link, boolean custom, boolean preload) {
        if (preload) {
            SUDWhiteDemoEntry.record("PREFETCH · ROUTE");
            return SUDGIWhite.route(activity, link, null);
        }
        // 在发起本局时读取选项，延迟交付的 View 不读取下一局的页面状态。
        boolean withMenu = SUDWhiteDemoEntry.menuEnabled(activity);
        SUDGIWhite.setViewProvider((context, params) -> {
            if (context == null || params == null || params.get(GAME_ID) == null || params.get(REQUEST_ID) == null) {
                return null;
            }
            return SUDWhiteDemoEntry.capsule(context, params.get(GAME_ID), params.get(REQUEST_ID), custom, withMenu);
        });
        SUDGIWhiteDemoMonitor record = new SUDGIWhiteDemoMonitor(++sequence, SUDWhiteDemoEntry.generation());
        String id = SUDGIWhite.route(activity, link, monitoring ? record : null);
        if (records.size() == MAX_ACTIVE_RECORDS) {
            records.remove(records.keySet().iterator().next()).detach();
        }
        records.put(id, record);
        record.state("OPEN", 0);
        return id;
    }

    @Override
    public void cancel(String id) {
        SUDGIWhite.cancelGameOpen(id);
        SUDGIWhiteDemoMonitor record = records.remove(id);
        if (record != null) {
            record.detach();
        }
    }

    @Override
    public void close(String id) {
        SUDGIWhite.closeGameInstance(id, null);
    }

    /** SDK 通过公开无参构造函数为每次初始化创建回调，迟到的通知不会借用新一代宿主。 */
    public static final class SUDGIWhiteDemoCallback implements SUDGIWhiteHostCallback {
        private final SUDGIWhiteDemoHost owner = installed;

        @Override
        public void onInitialized() {
            SUDWhiteDemoEntry.initialized(0);
        }

        @Override
        public void onInitializationFailed(SUDGIWhiteError error) {
            SUDWhiteDemoEntry.initialized(error.getCode());
        }

        @Override
        public void onCorePrefetchResult(String requestId, SUDGIWhiteError error) {
            SUDWhiteDemoEntry.record(error == null
                ? "CORE · ROUTE · OK" : "CORE · ROUTE · ERROR " + error.getCode());
        }

        @Override
        public AutoCloseable observeAccountChanges(Runnable onChanged) {
            return owner.auth.observe(onChanged, owner.bindInitialAccount);
        }

        @Override
        public void onLoginRequired(Activity activity, SUDGIWhiteLoginResult result) {
            owner.auth.authorize(activity, result);
        }

        @Override
        public void onGameViewReady(Activity activity, String id, SUDGIWhiteGameView view) {
            SUDWhiteDemoEntry.ready(activity, id, new SUDWhiteDemoGame() {
                @Override
                public View view() {
                    return view;
                }

                @Override
                public void start() {
                    view.onStart();
                }

                @Override
                public void resume() {
                    view.onResume();
                }

                @Override
                public void pause() {
                    view.onPause();
                }

                @Override
                public void stop() {
                    view.onStop();
                }

                @Override
                public boolean back() {
                    return view.onBackPressed();
                }

                @Override
                public void release() {
                    view.release();
                }
            });
        }

        @Override
        public void onGameOrientationRequested(Activity activity, String id, int requestedOrientation) {
            SUDWhiteDemoEntry.orientation(activity, id, requestedOrientation);
        }

        @Override
        public void onGameOpenFailed(Activity activity, String id, SUDGIWhiteError error) {
            report(id, SUDGIWhiteGameState.FAILED, error);
        }

        @Override
        public void onGameStateChanged(String id, String gameId, SUDGIWhiteGameState state, SUDGIWhiteError error) {
            report(id, state, error);
        }

        private void report(String id, SUDGIWhiteGameState state, SUDGIWhiteError error) {
            int code = error == null ? 0 : error.getCode();
            SUDGIWhiteDemoMonitor record = owner.records.get(id);
            if (record != null) {
                record.state(state.name(), code);
                if (state == SUDGIWhiteGameState.FAILED || state == SUDGIWhiteGameState.CLOSED
                    || state == SUDGIWhiteGameState.CANCELED) {
                    owner.records.remove(id);
                }
            }
            String codeFailure = error == SUDGIWhiteError.SUD_GI_WHITE_ERROR_AUTH_FAILED
                ? owner.auth.codeFailure() : null;
            SUDWhiteDemoEntry.changed(id, state.name(), code, codeFailure);
        }

        @Override
        public void onGameViewClosed(Activity activity, String id) {
            SUDWhiteDemoEntry.remove(activity, id);
        }
    }
}
