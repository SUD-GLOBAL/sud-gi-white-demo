package global.sud.features.whitedemo;

import android.app.Activity;
import android.net.Uri;
import android.view.View;
import java.util.List;

/** 示例壳将这组页面操作绑定到所选 White 产物。 */
public interface SUDWhiteDemoHost {
    interface SUDWhiteDemoGame {
        View view();

        void start();

        void resume();

        void pause();

        void stop();

        boolean back();

        void release();
    }

    enum SUDWhiteDemoAccount {
        A,
        B,
        SIGNED_OUT
    }

    void initialize(boolean embedded, boolean monitoring, boolean performance);

    String exampleLink();

    boolean acceptsExternalLink(Uri uri);

    SUDWhiteDemoAccount account();

    void select(SUDWhiteDemoAccount account);

    void detach(Activity activity);

    void stop();

    void prefetch(List<String> ids);

    void prefetch(String ids);

    String open(Activity activity, Uri link, boolean custom, boolean preload);

    void cancel(String id);

    void close(String id);
}
