package global.sud.features.whitedemo;

import global.sud.gi.white.demo.R;

import android.content.Context;
import android.content.Intent;
import android.graphics.Rect;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.lifecycle.ViewModelProvider;
import global.sud.features.whitedemo.SUDWhiteDemoHost.SUDWhiteDemoAccount;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/** 交互页只有一个宿主 View 槽，外部独立页请求分别跟踪。 */
public final class SUDWhiteDemoActivity extends ComponentActivity {
    private static final String FROM_HOME = "fromHome";
    private static final String PRELOAD_PATH = "preload";
    private static final String ID_SEPARATOR = ",";
    private EditText link;
    private EditText gameIds;
    private Button prefetch;
    private Button prefetchString;
    private View corePrefetch;
    private SUDWhiteDemoLaunches launches;
    private final Set<String> externalPending = new LinkedHashSet<>();
    private Button example;
    private RadioGroup accounts;
    private CheckBox monitoring;
    private CheckBox performance;
    private TextView diagnostics;
    private boolean bindingOptions;
    private boolean autoFinish;
    private CheckBox embedded;
    private CheckBox custom;
    private CheckBox menu;
    private Button load;
    private TextView status;
    private View root;
    private View form;
    private FrameLayout container;
    private SUDWhiteDemoHost.SUDWhiteDemoGame game;
    private String mountedId;
    // 新 View 必须挂载后才能加载。保留上一局到新局 RUNNING，加载失败时恢复同一个实例。
    private SUDWhiteDemoHost.SUDWhiteDemoGame previousGame;
    private String previousId;
    private int previousGameOrientation;
    private int orientationBeforeGame;
    private String requestId;
    private boolean accepted;
    private boolean started;
    private boolean resumed;
    private boolean inPicture;
    private String leavingPictureId;
    private boolean initialized;

    static Intent fromHome(Context context) {
        return new Intent(context, SUDWhiteDemoActivity.class)
            .putExtra(FROM_HOME, true)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        addOnPictureInPictureModeChangedListener(info -> pictureChanged(info.isInPictureInPictureMode()));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams params = getWindow().getAttributes();
            params.layoutInDisplayCutoutMode = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(params);
        }
        setContentView(R.layout.sud_white_demo_page_test);
        root = findViewById(R.id.sud_white_demo_page_root);
        WindowInsetsControllerCompat bars = WindowCompat.getInsetsController(getWindow(), root);
        bars.setAppearanceLightStatusBars(true);
        bars.setAppearanceLightNavigationBars(true);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets safe = game == null ? insets.getInsets(WindowInsetsCompat.Type.systemBars()
                | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime()) : Insets.NONE;
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });
        form = findViewById(R.id.sud_white_demo_page_form);
        container = findViewById(R.id.sud_white_demo_page_container);
        TextView title = findViewById(R.id.sud_white_demo_page_title);
        title.setText(getApplicationInfo().loadLabel(getPackageManager()));
        link = findViewById(R.id.sud_white_demo_page_link);
        String channel = Uri.parse(SUDWhiteDemoEntry.host.exampleLink()).getScheme();
        if (channel != null) {
            link.setHint(getString(R.string.sud_white_demo_page_hint, channel));
        }
        gameIds = findViewById(R.id.sud_white_demo_page_ids);
        prefetch = findViewById(R.id.sud_white_demo_page_prefetch);
        prefetchString = findViewById(R.id.sud_white_demo_page_prefetch_string);
        prefetch.setOnClickListener(view -> prefetchGames(prefetch));
        prefetchString.setOnClickListener(view -> prefetchGames(prefetchString));
        embedded = findViewById(R.id.sud_white_demo_page_embedded);
        custom = findViewById(R.id.sud_white_demo_page_custom);
        if (SUDWhiteDemoEntry.menu != null) {
            menu = SUDWhiteDemoEntry.menu.addOption(custom);
            corePrefetch = SUDWhiteDemoEntry.menu.addCorePrefetch((View) prefetch.getParent());
            // 由当前进程统一回填，防止系统恢复旧页面时覆盖最新选择。
            custom.setSaveEnabled(false);
            menu.setSaveEnabled(false);
            custom.setOnCheckedChangeListener((button, checked) -> updateCapsuleOptions());
            menu.setOnCheckedChangeListener((button, checked) -> updateCapsuleOptions());
        }
        load = findViewById(R.id.sud_white_demo_page_load);
        status = findViewById(R.id.sud_white_demo_page_status);
        accounts = findViewById(R.id.sud_white_demo_page_accounts);
        monitoring = findViewById(R.id.sud_white_demo_page_monitor);
        performance = findViewById(R.id.sud_white_demo_page_performance);
        diagnostics = findViewById(R.id.sud_white_demo_page_records);
        example = findViewById(R.id.sud_white_demo_page_example);
        example.setOnClickListener(view -> {
            link.setText(SUDWhiteDemoEntry.host.exampleLink());
            load();
        });
        embedded.setOnCheckedChangeListener((button, enabled) -> configure());
        monitoring.setOnCheckedChangeListener((button, enabled) -> configure());
        performance.setOnCheckedChangeListener((button, enabled) -> configure());
        accounts.setOnCheckedChangeListener((group, selected) -> {
            if (!bindingOptions && selected != View.NO_ID) {
                SUDWhiteDemoAccount account = SUDWhiteDemoAccount.SIGNED_OUT;
                if (selected == R.id.sud_white_demo_page_a) {
                    account = SUDWhiteDemoAccount.A;
                } else if (selected == R.id.sud_white_demo_page_b) {
                    account = SUDWhiteDemoAccount.B;
                }
                launches.discard();
                SUDWhiteDemoEntry.select(account);
            }
        });
        load.setOnClickListener(button -> load());
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
            | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                back();
            }
        });
        launches = new ViewModelProvider(this).get(SUDWhiteDemoLaunches.class);
        if (state == null) {
            launches.externalPage = launches.receive(getIntent());
        }
        if (Intent.ACTION_VIEW.equals(getIntent().getAction())) {
            setIntent(new Intent(this, SUDWhiteDemoActivity.class));
        }
        SUDWhiteDemoEntry.attach(this);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (launches.receive(intent)) {
            dispatch();
        }
    }

    private void configure() {
        if (!bindingOptions) {
            SUDWhiteDemoEntry.configure(embedded.isChecked(), monitoring.isChecked(), performance.isChecked());
        }
    }

    private void updateCapsuleOptions() {
        if (!bindingOptions) {
            SUDWhiteDemoEntry.setCapsuleOptions(custom.isChecked(), menuEnabled());
        }
    }

    void capsuleOptions(boolean useCustom, boolean withMenu) {
        if (menu == null) {
            return;
        }
        bindingOptions = true;
        custom.setChecked(useCustom);
        menu.setChecked(withMenu);
        bindingOptions = false;
    }

    boolean menuEnabled() {
        return menu != null && menu.isChecked();
    }

    void options(boolean mode, boolean monitor, boolean metrics, SUDWhiteDemoAccount account) {
        bindingOptions = true;
        embedded.setChecked(mode);
        monitoring.setChecked(monitor);
        performance.setChecked(metrics);
        int choice = R.id.sud_white_demo_page_sign_out;
        if (account == SUDWhiteDemoAccount.A) {
            choice = R.id.sud_white_demo_page_a;
        } else if (account == SUDWhiteDemoAccount.B) {
            choice = R.id.sud_white_demo_page_b;
        }
        accounts.check(choice);
        bindingOptions = false;
    }

    void records(String text) {
        diagnostics.setText(text);
    }

    private void dispatch() {
        if (!initialized || !resumed || isDestroyed() || isFinishing()) {
            return;
        }
        Uri linkUri;
        boolean preloadOnly = false;
        while ((linkUri = launches.next()) != null) {
            if (PRELOAD_PATH.equals(linkUri.getLastPathSegment())) {
                SUDWhiteDemoEntry.host.open(this, linkUri, false, true);
                preloadOnly = true;
                if (requestId == null && externalPending.isEmpty()) {
                    status.setText(R.string.sud_white_demo_page_preload);
                }
                continue;
            }
            if (embedded.isChecked()) {
                if (previousGame != null) {
                    releaseMounted();
                } else if (requestId != null && !requestId.equals(mountedId)) {
                    SUDWhiteDemoEntry.host.cancel(requestId);
                }
                autoFinish = launches.externalPage;
                open(linkUri);
            } else {
                externalPending.add(SUDWhiteDemoEntry.host.open(this, linkUri, custom.isChecked(), false));
                status.setText(R.string.sud_white_demo_page_wait);
                updatePrefetch();
            }
        }
        if (preloadOnly) {
            finishExternal();
        }
    }

    private void finishExternal() {
        if (launches.externalPage && launches.empty() && requestId == null && externalPending.isEmpty()
            && launches.externalActive.isEmpty()) {
            finish();
        }
    }

    private void exposeExample() {
        if (!launches.externalPage && !launches.exposed && initialized && resumed && example.isShown()
            && example.getGlobalVisibleRect(new Rect())) {
            String id = Uri.parse(SUDWhiteDemoEntry.host.exampleLink()).getLastPathSegment();
            if (id != null && !id.isEmpty()) {
                launches.exposed = true;
                SUDWhiteDemoEntry.host.prefetch(Collections.singletonList(id));
                SUDWhiteDemoEntry.record("PREFETCH · LIST");
            }
        }
    }

    void initialization(boolean ready, int error) {
        initialized = ready;
        updatePrefetch();
        load.setEnabled(ready || error != 0);
        if (error != 0) {
            status.setText(getString(R.string.sud_white_demo_page_error, error));
        } else {
            status.setText(ready ? R.string.sud_white_demo_page_ready : R.string.sud_white_demo_page_wait);
        }
        dispatch();
        example.post(this::exposeExample);
    }

    private void updatePrefetch() {
        boolean enabled = initialized && requestId == null;
        boolean optionsEnabled = enabled && externalPending.isEmpty() && launches.externalActive.isEmpty();
        embedded.setEnabled(optionsEnabled);
        monitoring.setEnabled(optionsEnabled);
        performance.setEnabled(optionsEnabled);
        example.setEnabled(enabled);
        gameIds.setEnabled(enabled);
        prefetch.setEnabled(enabled);
        prefetchString.setEnabled(enabled);
        if (corePrefetch != null) {
            corePrefetch.setEnabled(enabled);
        }
    }

    private void prefetchGames(Button button) {
        if (!initialized || requestId != null) {
            return;
        }
        Set<String> ids = new LinkedHashSet<>();
        String input = gameIds.getText().toString();
        for (String value : input.split(ID_SEPARATOR)) {
            String id = value.trim();
            if (!id.isEmpty()) {
                ids.add(id);
            }
        }
        if (ids.isEmpty() || input.contains("，") || input.contains("://")) {
            gameIds.setError(getString(R.string.sud_white_demo_page_ids_hint));
            gameIds.requestFocus();
            return;
        }
        gameIds.setError(null);
        hideKeyboard();
        if (button == prefetchString) {
            SUDWhiteDemoEntry.host.prefetch(String.join(ID_SEPARATOR, ids));
        } else {
            SUDWhiteDemoEntry.host.prefetch(new ArrayList<>(ids));
        }
        // 接口没有下载完成回调，状态只说明本次向 SDK 传入的 ID 数量。
        status.setText(getString(R.string.sud_white_demo_page_prefetch_called, ids.size(), button.getText()));
    }

    private void hideKeyboard() {
        InputMethodManager keyboard = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (keyboard != null) {
            keyboard.hideSoftInputFromWindow(form.getWindowToken(), 0);
        }
    }

    private void load() {
        if (!initialized) {
            configure();
            return;
        }
        if (requestId != null) {
            leave();
            return;
        }
        String value = link.getText().toString().trim();
        if (value.isEmpty()) {
            link.setError(getString(R.string.sud_white_demo_page_required));
            link.requestFocus();
            return;
        }
        hideKeyboard();
        Uri uri = Uri.parse(value);
        if (PRELOAD_PATH.equals(uri.getLastPathSegment())) {
            SUDWhiteDemoEntry.host.open(this, uri, false, true);
            status.setText(R.string.sud_white_demo_page_preload);
            return;
        }
        open(uri);
    }

    private void open(Uri uri) {
        accepted = false;
        requestId = SUDWhiteDemoEntry.host.open(this, uri, custom.isChecked(), false);
        updatePrefetch();
        custom.setEnabled(false);
        if (menu != null) {
            menu.setEnabled(false);
        }
        link.setEnabled(false);
        load.setText(android.R.string.cancel);
        status.setText(R.string.sud_white_demo_page_wait);
    }

    boolean mount(String id, SUDWhiteDemoHost.SUDWhiteDemoGame value) {
        if (!id.equals(requestId) || id.equals(mountedId) || isFinishing() || isDestroyed()) {
            return false;
        }
        if (game != null) {
            previousGame = game;
            previousId = mountedId;
            previousGameOrientation = getRequestedOrientation();
            if (resumed || (started && inPicture)) {
                game.pause();
            }
            if (started) {
                game.stop();
            }
            game.view().setVisibility(View.INVISIBLE);
        } else {
            // 替换游戏期间保留进入第一局前的宿主方向策略。
            orientationBeforeGame = getRequestedOrientation();
        }
        mountedId = id;
        game = value;
        showGame(true);
        container.addView(game.view(), FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        startMounted();
        return true;
    }

    private void startMounted() {
        if (started) {
            game.start();
        }
        if (resumed || (started && inPicture)) {
            game.resume();
        }
    }

    // 宿主模式的窗口由 Demo 管理，SDK 收到的只有游戏容器。
    private void showGame(boolean visible) {
        status.setVisibility(visible ? View.GONE : View.VISIBLE);
        form.setVisibility(visible ? View.GONE : View.VISIBLE);
        container.setVisibility(visible ? View.VISIBLE : View.GONE);
        WindowInsetsControllerCompat bars = WindowCompat.getInsetsController(getWindow(), root);
        if (visible) {
            root.setPadding(0, 0, 0, 0);
            bars.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            bars.hide(WindowInsetsCompat.Type.systemBars());
        } else {
            bars.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_DEFAULT);
            bars.show(WindowInsetsCompat.Type.systemBars());
        }
        ViewCompat.requestApplyInsets(root);
    }

    void requestGameOrientation(String id, int requestedOrientation) {
        if (id.equals(mountedId)) {
            applyOrientation(requestedOrientation);
        }
    }

    private void applyOrientation(int requestedOrientation) {
        if (!isFinishing() && !isDestroyed() && getRequestedOrientation() != requestedOrientation) {
            setRequestedOrientation(requestedOrientation);
        }
    }

    private void releaseMounted() {
        String id = mountedId;
        game.release();
        remove(id);
    }

    private void releasePrevious() {
        if (previousGame != null) {
            String id = previousId;
            previousGame.release();
            remove(id);
        }
    }

    void remove(String id) {
        if (id.equals(previousId) && previousGame != null) {
            container.removeView(previousGame.view());
            previousGame = null;
            previousId = null;
        } else if (id.equals(mountedId) && game != null) {
            container.removeView(game.view());
            // 退出画中画和 onStop 之间加载失败时，待关闭的仍是这个窗口里恢复的上一局。
            if (id.equals(leavingPictureId)) {
                leavingPictureId = previousId;
            }
            game = previousGame;
            mountedId = previousId;
            previousGame = null;
            previousId = null;
            if (game == null) {
                showGame(false);
                applyOrientation(orientationBeforeGame);
            } else {
                applyOrientation(previousGameOrientation);
                game.view().setVisibility(View.VISIBLE);
                startMounted();
            }
        }
    }

    private void showFailure(int error, String codeFailure) {
        if (codeFailure == null) {
            status.setText(getString(R.string.sud_white_demo_page_error, error));
        } else {
            status.setText(getString(R.string.sud_white_demo_page_code_failed, codeFailure, error));
        }
    }

    void pictureInPicture(String id) {
        if (accepted && id.equals(requestId) && game == null && !embedded.isChecked()) {
            // 独立页接管该局。保留对终态的跟踪，避免更改全局配置重启 SDK。
            launches.externalActive.add(id);
            clear();
        }
    }

    void changed(String id, String state, int error, String codeFailure) {
        if (externalPending.contains(id) || launches.externalActive.contains(id)) {
            if ("ACCEPTED".equals(state)) {
                externalPending.remove(id);
                launches.externalActive.add(id);
            } else if ("RUNNING".equals(state) && launches.externalPage) {
                // 独立游戏页已接管本局，退出时应直接回到外链来源。
                launches.externalActive.remove(id);
                finishExternal();
            } else if ("FAILED".equals(state) || "CLOSED".equals(state) || "CANCELED".equals(state)) {
                externalPending.remove(id);
                launches.externalActive.remove(id);
                updatePrefetch();
                if (requestId != null) {
                    return;
                }
                if (error == 0) {
                    status.setText(R.string.sud_white_demo_page_closed);
                    finishExternal();
                } else {
                    showFailure(error, codeFailure);
                }
            }
            return;
        }
        if (!id.equals(requestId)) {
            return;
        }
        switch (state) {
            case "ACCEPTED":
                accepted = true;
                load.setText(R.string.sud_white_demo_page_close);
                status.setText(R.string.sud_white_demo_page_wait);
                break;
            case "RUNNING":
                releasePrevious();
                status.setText(R.string.sud_white_demo_page_running);
                break;
            case "FAILED":
            case "CLOSED":
            case "CANCELED":
                // onGameViewClosed 先于终态到达，交付前失败则没有 View 需要移除。
                if (game != null && !id.equals(mountedId)) {
                    requestId = mountedId;
                    accepted = true;
                    load.setText(R.string.sud_white_demo_page_close);
                    if (error != 0 && resumed) {
                        String message = getString(R.string.sud_white_demo_page_error, error);
                        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                    }
                    return;
                }
                clear();
                if (error == 0) {
                    status.setText(R.string.sud_white_demo_page_closed);
                    if (autoFinish) {
                        finishExternal();
                    }
                } else {
                    showFailure(error, codeFailure);
                }
                break;
            default:
                status.setText(R.string.sud_white_demo_page_wait);
        }
    }

    private void leave() {
        releasePrevious();
        if (requestId != null && !requestId.equals(mountedId)) {
            if (accepted) {
                SUDWhiteDemoEntry.host.close(requestId);
            } else {
                SUDWhiteDemoEntry.host.cancel(requestId);
            }
        }
        if (game != null) {
            releaseMounted();
        }
        clear();
        status.setText(R.string.sud_white_demo_page_closed);
    }

    private void clear() {
        if (game != null) {
            remove(requestId);
        }
        requestId = null;
        updatePrefetch();
        accepted = false;
        custom.setEnabled(true);
        if (menu != null) {
            menu.setEnabled(true);
        }
        link.setEnabled(true);
        load.setText(R.string.sud_white_demo_page_load);
    }

    private void back() {
        if (game != null && game.back()) {
            return;
        }
        if (previousGame != null) {
            releaseMounted();
            requestId = mountedId;
            accepted = true;
            return;
        }
        if (requestId != null) {
            leave();
            finishExternal();
            return;
        }
        // 切换渲染模式会销毁旧 SDK 及其大厅，只有栈底已丢失时才重新打开启动入口。
        if (isTaskRoot() && getIntent().getBooleanExtra(FROM_HOME, false)) {
            Intent home = getPackageManager().getLaunchIntentForPackage(getPackageName());
            if (home != null && !getComponentName().equals(home.getComponent())) {
                startActivity(home.setFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
            }
        }
        finish();
    }

    @Override
    protected void onStart() {
        super.onStart();
        started = true;
        if (game != null) {
            startMounted();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        leavingPictureId = null;
        if (game != null) {
            game.resume();
        }
        dispatch();
        example.post(this::exposeExample);
    }

    @Override
    protected void onPause() {
        resumed = false;
        if (game != null && !inPicture) {
            game.pause();
        }
        super.onPause();
    }

    @Override
    protected void onStop() {
        started = false;
        if (game != null) {
            game.stop();
            closeDismissedPicture();
        }
        super.onStop();
    }

    private void pictureChanged(boolean entered) {
        if (entered == inPicture) {
            return;
        }
        inPicture = entered;
        // 仅处理本页实际挂载的游戏，独立页和后续替换进来的游戏各自管理退出。
        leavingPictureId = !entered && !resumed ? mountedId : null;
        if (entered && started && !resumed && game != null) {
            game.resume();
        }
        closeDismissedPicture();
    }

    private void closeDismissedPicture() {
        if (!started && !isChangingConfigurations() && leavingPictureId != null && leavingPictureId.equals(mountedId)) {
            releasePrevious();
            releaseMounted();
        }
    }

    @Override
    protected void onDestroy() {
        if (corePrefetch != null) {
            corePrefetch.setEnabled(false);
        }
        for (String id : externalPending) {
            SUDWhiteDemoEntry.host.cancel(id);
        }
        externalPending.clear();
        if (requestId != null) {
            if (game != null || !accepted) {
                leave();
            } else if (isChangingConfigurations() && !embedded.isChecked()) {
                launches.externalActive.add(requestId);
            }
        }
        SUDWhiteDemoEntry.detach(this);
        super.onDestroy();
    }
}
