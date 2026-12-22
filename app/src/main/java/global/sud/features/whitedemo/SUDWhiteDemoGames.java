package global.sud.features.whitedemo;

import global.sud.gi.white.demo.R;

import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.core.util.Consumer;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.bitmap.CenterCrop;
import com.bumptech.glide.load.resource.bitmap.RoundedCorners;

/** 名称和图标取自白标 App 正式环境的首页和搜索结果，首项沿用宿主预加载的示例游戏。 */
final class SUDWhiteDemoGames {
    private static final String ICON_BASE = "https://op-assets.sudden.ltd/resource/img/";
    private static final int ICON_RADIUS_DP = 16;

    enum Game {
        SAMPLE(null, R.string.sud_white_demo_page_sniper, R.string.sud_white_demo_page_puzzle,
            "20260902/176313140.jpg"),
        FRUIT("2095038783054589954", R.string.sud_white_demo_page_fruit, R.string.sud_white_demo_page_matching,
            "20260902/1531642427.jpeg"),
        APOCALYPSE("2100573452631330817", R.string.sud_white_demo_page_apocalypse,
            R.string.sud_white_demo_page_strategy, "20260917/444300d56a7e43ddb0cf49b02ed420d8.png"),
        PANDA("2100397494041366529", R.string.sud_white_demo_page_panda, R.string.sud_white_demo_page_matching,
            "20260917/1737685745.jpg"),
        PETS("2102721844491505665", R.string.sud_white_demo_page_pets, R.string.sud_white_demo_page_matching,
            "20261022/46841697b08e446796e0471b1922dac3.png");

        final String id;
        final int title;
        final int genre;
        final String icon;

        Game(String id, int title, int genre, String icon) {
            this.id = id;
            this.title = title;
            this.genre = genre;
            this.icon = icon;
        }

        String link(String example) {
            if (this == SAMPLE) {
                return example;
            }
            return Uri.parse(example).buildUpon().path(id).clearQuery().fragment(null).build().toString();
        }
    }

    private SUDWhiteDemoGames() {
    }

    static void bind(ViewGroup rows, String example, Consumer<String> onPlay) {
        LayoutInflater inflater = LayoutInflater.from(rows.getContext());
        int radius = Math.round(ICON_RADIUS_DP * rows.getResources().getDisplayMetrics().density);
        for (Game game : Game.values()) {
            View row = inflater.inflate(R.layout.sud_white_demo_page_game_row, rows, false);
            TextView title = row.findViewById(R.id.sud_white_demo_page_game_name);
            TextView genre = row.findViewById(R.id.sud_white_demo_page_game_genre);
            ImageView icon = row.findViewById(R.id.sud_white_demo_page_game_icon);
            title.setText(game.title);
            genre.setText(game.genre);
            row.setOnClickListener(view -> onPlay.accept(game.link(example)));
            rows.addView(row);
            Glide.with(icon).load(ICON_BASE + game.icon)
                .transform(new CenterCrop(), new RoundedCorners(radius))
                .into(icon);
        }
    }
}
