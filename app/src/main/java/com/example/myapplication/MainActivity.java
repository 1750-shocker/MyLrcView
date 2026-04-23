package com.example.myapplication;

import android.graphics.Color;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.lrc.LrcParser;
import com.example.lrc.LyricView;

public class MainActivity extends AppCompatActivity {

    private static final String SAMPLE_LRC =
            "[00:00.10]第一行歌词\n" +
            "[00:05.50]第二行：稍微长一点看看是否正常\n" +
            "[00:10.00]第三行歌词 —— 这一行故意写得非常非常非常长，用来测试自动换行的表现\n" +
            "[00:15.00]第四行\n" +
            "[00:20.00]第五行：当前高亮行\n" +
            "[00:25.00]第六行\n" +
            "[00:30.00]第七行\n" +
            "[00:35.00]第八行\n" +
            "[00:40.00]第九行\n" +
            "[00:45.00]第十行 end\n";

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

        LyricView lyric = findViewById(R.id.lyric_view);
        lyric.setNormalColor(Color.parseColor("#888888"));
        lyric.setActiveColor(Color.WHITE);
        lyric.setLyrics(LrcParser.parseLrc(SAMPLE_LRC));
        lyric.setProgress(22000);  // 落在"第五行"
    }
}
