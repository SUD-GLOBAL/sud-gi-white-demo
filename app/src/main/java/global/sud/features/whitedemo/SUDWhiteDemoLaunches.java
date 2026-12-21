package global.sud.features.whitedemo;

import android.content.Intent;
import android.net.Uri;
import androidx.lifecycle.ViewModel;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.Set;

/** 每次 Intent 投递独立排队。旋转保留尚未分发的链接，不把外部数据写入页面存档。 */
public final class SUDWhiteDemoLaunches extends ViewModel {
    private static final int MAX_PENDING = 32;
    private static final int MAX_URI_LENGTH = 16 * 1024;
    private final Deque<Uri> links = new ArrayDeque<>();
    final Set<String> externalActive = new LinkedHashSet<>();
    boolean externalPage;
    boolean exposed;

    boolean receive(Intent intent) {
        if (intent == null || !Intent.ACTION_VIEW.equals(intent.getAction()) || intent.getData() == null
            || (intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) {
            return false;
        }
        Uri uri = intent.getData();
        if (!uri.isHierarchical() || uri.toString().length() > MAX_URI_LENGTH || links.size() >= MAX_PENDING
            || !SUDWhiteDemoEntry.host.acceptsExternalLink(uri)) {
            SUDWhiteDemoEntry.record("ROUTE · REJECTED");
            return false;
        }
        links.addLast(uri);
        return true;
    }

    Uri next() {
        return links.pollFirst();
    }

    boolean empty() {
        return links.isEmpty();
    }

    void discard() {
        links.clear();
    }
}
