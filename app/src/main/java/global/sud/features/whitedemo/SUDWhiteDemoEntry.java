package global.sud.features.whitedemo;

import global.sud.gi.white.demo.R;

import android.app.Activity;
import android.content.Context;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import androidx.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.Set;
import java.util.WeakHashMap;

/** 跨页面的初始化结果只保留状态值，页面销毁后不持有旧的游戏布局。 */
public final class SUDWhiteDemoEntry {
    /** 仅负责装配。测试选项在当前进程内共享，按钮和弹窗由本局持有。 */
    public interface SUDWhiteDemoMenu {
        CheckBox addOption(CheckBox custom);

        View addCorePrefetch(View gameButtons);

        void bind(Context context, @Nullable Button more, String gameId, String requestId, boolean enabled);
    }

    static SUDWhiteDemoHost host;
    static SUDWhiteDemoMenu menu;
    private static final String TAG = "SUDWhiteDemo";
    private static final int MAX_RECORDS = 60;
    private static final Deque<String> records = new ArrayDeque<>();
    private static final Set<SUDWhiteDemoActivity> pages = Collections.newSetFromMap(new WeakHashMap<>());
    private static long generation;
    private static boolean monitoring;
    private static boolean performance;
    private static boolean customCapsule;
    private static boolean testMenu;
    private static boolean initialized;
    private static boolean initializing;
    private static boolean mode;
    private static int error;

    private SUDWhiteDemoEntry() {
    }

    public static void install(SUDWhiteDemoHost value) {
        if (host == value) {
            return;
        }
        if (host != null) {
            host.stop();
        }
        pages.clear();
        menu = null;
        resetRecords();
        monitoring = false;
        performance = false;
        customCapsule = false;
        testMenu = false;
        initializing = false;
        initialized = false;
        mode = false;
        error = 0;
        host = value;
        // Application 先注册 SDK，页面等就绪回调再提交链接。
        if (value != null) {
            initializing = true;
            value.initialize(mode, monitoring, performance);
        }
    }

    static void attach(SUDWhiteDemoActivity page) {
        pages.add(page);
        page.options(mode, monitoring, performance, host.account());
        page.capsuleOptions(customCapsule, testMenu);
        page.initialization(initialized, error);
        page.records(String.join("\n", records));
    }

    static void detach(SUDWhiteDemoActivity page) {
        pages.remove(page);
        host.detach(page);
    }

    // 外链可能新建页面。只同步下一局的选择，不重启 SDK 或替换当前游戏的胶囊。
    static void setCapsuleOptions(boolean custom, boolean withMenu) {
        customCapsule = custom;
        testMenu = withMenu;
        for (SUDWhiteDemoActivity page : new ArrayList<>(pages)) {
            page.capsuleOptions(custom, withMenu);
        }
    }

    static void configure(boolean embedded, boolean monitor, boolean metrics) {
        if (mode != embedded || monitoring != monitor || performance != metrics || error != 0) {
            host.stop();
            initialized = false;
            initializing = false;
            error = 0;
        }
        mode = embedded;
        monitoring = monitor;
        performance = metrics;
        for (SUDWhiteDemoActivity page : new ArrayList<>(pages)) {
            page.options(mode, monitoring, performance, host.account());
            page.initialization(initialized, error);
        }
        if (!initializing && !initialized) {
            initializing = true;
            host.initialize(mode, monitoring, performance);
        }
    }

    static void select(SUDWhiteDemoHost.SUDWhiteDemoAccount account) {
        host.select(account);
        for (SUDWhiteDemoActivity page : new ArrayList<>(pages)) {
            page.options(mode, monitoring, performance, account);
        }
    }

    public static void initialized(int code) {
        error = code;
        initializing = false;
        initialized = code == 0;
        record(code == 0 ? "SDK · READY" : "SDK · " + code);
        for (SUDWhiteDemoActivity page : new ArrayList<>(pages)) {
            page.initialization(initialized, code);
        }
    }

    public static void ready(Activity activity, String id, SUDWhiteDemoHost.SUDWhiteDemoGame game) {
        if (!(activity instanceof SUDWhiteDemoActivity) || !pages.contains((SUDWhiteDemoActivity) activity)
            || !((SUDWhiteDemoActivity) activity).mount(id, game)) {
            game.release();
        }
    }

    public static void orientation(Activity activity, String id, int requestedOrientation) {
        if (activity instanceof SUDWhiteDemoActivity && pages.contains((SUDWhiteDemoActivity) activity)) {
            ((SUDWhiteDemoActivity) activity).requestGameOrientation(id, requestedOrientation);
        }
    }

    public static void remove(Activity activity, String id) {
        if (activity instanceof SUDWhiteDemoActivity && pages.contains((SUDWhiteDemoActivity) activity)) {
            ((SUDWhiteDemoActivity) activity).remove(id);
        }
    }

    /** 独立游戏进入画中画后，启动页可继续处理新的游戏链接。 */
    public static void pictureInPicture(String id) {
        for (SUDWhiteDemoActivity page : new ArrayList<>(pages)) {
            page.pictureInPicture(id);
        }
    }

    public static void changed(String id, String state, int code, String codeFailure) {
        for (SUDWhiteDemoActivity page : new ArrayList<>(pages)) {
            page.changed(id, state, code, codeFailure);
        }
    }

    public static long generation() {
        return generation;
    }

    public static void resetRecords() {
        generation++;
        records.clear();
        for (SUDWhiteDemoActivity page : new ArrayList<>(pages)) {
            page.records("");
        }
    }

    /** 仅接收归一化诊断字段，不接收原始链接、凭据、错误文本或监控对象。 */
    public static void record(String summary) {
        Log.i(TAG, summary);
        if (records.size() == MAX_RECORDS) {
            records.removeLast();
        }
        records.addFirst(summary);
        String text = String.join("\n", records);
        for (SUDWhiteDemoActivity page : new ArrayList<>(pages)) {
            page.records(text);
        }
    }

    public static void setMenu(@Nullable SUDWhiteDemoMenu value) {
        menu = value;
    }

    public static boolean menuEnabled(Activity activity) {
        return activity instanceof SUDWhiteDemoActivity && ((SUDWhiteDemoActivity) activity).menuEnabled();
    }

    @Nullable
    public static View capsule(Context context, String gameId, String id, boolean custom, boolean withMenu) {
        View bar = custom ? SUDWhiteDemoCapsule.create(context, gameId, () -> host.close(id)) : null;
        if (menu != null) {
            Button more = bar == null ? null : bar.findViewById(R.id.sud_white_demo_page_more);
            menu.bind(context, more, gameId, id, withMenu);
        }
        return bar;
    }
}
