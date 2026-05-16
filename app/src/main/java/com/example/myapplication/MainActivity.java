package com.example.myapplication;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.lrc.LrcParser;
import com.example.lrc.LyricView;

public class MainActivity extends AppCompatActivity {

    private static final String SAMPLE_AI_DOCUMENT = "["
            + "{\"start\":50,\"end\":4470,\"text\":\"顺为反逆则先。\",\"wordPieces\":["
            + "{\"start\":50,\"end\":650,\"word\":\"顺\"},"
            + "{\"start\":650,\"end\":1250,\"word\":\"为\"},"
            + "{\"start\":1250,\"end\":1850,\"word\":\"反\"},"
            + "{\"start\":1850,\"end\":2450,\"word\":\"逆\"},"
            + "{\"start\":2450,\"end\":3050,\"word\":\"则\"},"
            + "{\"start\":3050,\"end\":3850,\"word\":\"先\"},"
            + "{\"start\":3850,\"end\":4470,\"word\":\"。\"}"
            + "]},"
            + "{\"start\":4600,\"end\":9800,\"text\":\"这是第二句文稿，用来验证整行放大而颜色逐字推进。\",\"wordPieces\":["
            + "{\"start\":4600,\"end\":5000,\"word\":\"这\"},"
            + "{\"start\":5000,\"end\":5400,\"word\":\"是\"},"
            + "{\"start\":5400,\"end\":5800,\"word\":\"第\"},"
            + "{\"start\":5800,\"end\":6200,\"word\":\"二\"},"
            + "{\"start\":6200,\"end\":6600,\"word\":\"句\"},"
            + "{\"start\":6600,\"end\":7000,\"word\":\"文稿\"},"
            + "{\"start\":7000,\"end\":7400,\"word\":\"，\"},"
            + "{\"start\":7400,\"end\":7900,\"word\":\"用来\"},"
            + "{\"start\":7900,\"end\":8400,\"word\":\"验证\"},"
            + "{\"start\":8400,\"end\":9000,\"word\":\"整行放大\"},"
            + "{\"start\":9000,\"end\":9400,\"word\":\"而\"},"
            + "{\"start\":9400,\"end\":9800,\"word\":\"颜色逐字推进。\"}"
            + "]},"
            + "{\"start\":10000,\"end\":15200,\"text\":\"如果没有词级时间，组件仍然会退化为整行高亮。\",\"wordPieces\":[]}"
            + "]";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private long simulatedMs = 0L;
    private static final long TICK_MS = 50L;
    private LyricView lyric;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            simulatedMs += TICK_MS;
            lyric.setProgress(simulatedMs);
            handler.postDelayed(this, TICK_MS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        lyric = findViewById(R.id.lyric_view);
        lyric.setLyrics(LrcParser.parseHimalayaAiDocument(SAMPLE_AI_DOCUMENT));
        lyric.setOnSeekListener(timeMs -> simulatedMs = timeMs);
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
    }
}
