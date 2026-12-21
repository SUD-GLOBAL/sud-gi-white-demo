package global.sud.features.whitedemo;

import global.sud.gi.white.demo.R;

import android.app.AlertDialog;
import android.content.Context;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;

/** 每一局独立持有自己的更多面板，不向 SDK 传递 Dialog。 */
final class SUDWhiteDemoCapsule implements View.OnAttachStateChangeListener {
    private AlertDialog panel;

    private SUDWhiteDemoCapsule() {
    }

    static View create(Context context, String gameId, Runnable close) {
        View bar = LayoutInflater.from(context).inflate(R.layout.sud_white_demo_page_capsule,
            new FrameLayout(context), false);
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) bar.getLayoutParams();
        params.gravity = Gravity.TOP | Gravity.END;
        Button more = bar.findViewById(R.id.sud_white_demo_page_more);
        SUDWhiteDemoCapsule capsule = new SUDWhiteDemoCapsule();
        bar.addOnAttachStateChangeListener(capsule);
        more.setOnClickListener(button -> capsule.show(button.getContext(), gameId));
        bar.findViewById(R.id.sud_white_demo_page_close).setOnClickListener(button -> close.run());
        return bar;
    }

    private void show(Context context, String gameId) {
        if (panel == null) {
            panel = new AlertDialog.Builder(context)
                .setTitle(R.string.sud_white_demo_page_more_title)
                .setMessage(context.getString(R.string.sud_white_demo_page_game, gameId))
                .setPositiveButton(android.R.string.ok, null)
                .create();
            panel.setOnDismissListener(dialog -> {
                if (dialog == panel) {
                    panel = null;
                }
            });
            panel.show();
        }
    }

    @Override
    public void onViewDetachedFromWindow(View view) {
        if (panel != null) {
            panel.dismiss();
            panel = null;
        }
    }

    @Override
    public void onViewAttachedToWindow(View view) {
    }
}
