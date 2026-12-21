package global.sud.gi.white.demo;

import android.app.Application;
import global.sud.gi.white.demohost.SUDGIWhiteDemoHost;

/** 外发示例的取码与 SDK 均使用正式环境。替换授权源时保留宿主回调。 */
public class SUDWhiteDemoApplication extends Application {
    private static final String PRO_ENDPOINT = "https://cn-app.sudbiz.cloud";
    private static final String CHANNEL = "whitedemo";
    private static final String SAMPLE_GAME = "2112838196121112577";
    private static final boolean ACCEPT_EXTERNAL_LINKS = false;
    private static final boolean CHANNEL_VERIFIES_IDENTITY = false;

    @Override
    public void onCreate() {
        super.onCreate();
        SUDGIWhiteDemoHost.install(this, PRO_ENDPOINT, CHANNEL, SAMPLE_GAME, null,
            ACCEPT_EXTERNAL_LINKS, CHANNEL_VERIFIES_IDENTITY, BuildConfig.SUD_DEMO_FULL_KIT);
    }
}
