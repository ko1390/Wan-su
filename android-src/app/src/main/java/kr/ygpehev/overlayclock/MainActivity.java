package kr.ygpehev.overlayclock;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Simple head-unit-friendly settings screen for Always-On Overlay Clock (Android 4.4.2).
 */
public class MainActivity extends Activity {
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(OverlayClockService.PREFS_NAME, Context.MODE_PRIVATE);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.rgb(22, 24, 28));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(40, 32, 40, 40);
        scroll.addView(root);

        TextView title = makeLabel("상시 시계 설정 (Gen5W · YGPEHEV)", 24, Color.WHITE);
        root.addView(title);

        final CheckBox cbEnabled = makeCheck("시계 오버레이 켜기", prefs.getBoolean(OverlayClockService.KEY_ENABLED, true));
        final CheckBox cb24h = makeCheck("24시간 형식 사용", prefs.getBoolean(OverlayClockService.KEY_FORMAT_24H, true));
        final CheckBox cbSec = makeCheck("초 단위 표시", prefs.getBoolean(OverlayClockService.KEY_SHOW_SECONDS, false));
        final CheckBox cbHide2015 = makeCheck("GPS 동기화 전(2015년)에는 '--:--' 표시", prefs.getBoolean(OverlayClockService.KEY_HIDE_BEFORE_2020, true));

        root.addView(cbEnabled);
        root.addView(cb24h);
        root.addView(cbSec);
        root.addView(cbHide2015);

        root.addView(makeLabel("화면 위치", 18, Color.LTGRAY));
        final Spinner spinnerPos = new Spinner(this);
        String[] positions = new String[]{"왼쪽 위", "가운데 위", "오른쪽 위 (추천)", "왼쪽 아래", "오른쪽 아래"};
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                this, android.R.layout.simple_spinner_dropdown_item, positions);
        spinnerPos.setAdapter(adapter);
        spinnerPos.setSelection(prefs.getInt(OverlayClockService.KEY_GRAVITY_INDEX, 2));
        root.addView(spinnerPos);

        int initFont = prefs.getInt(OverlayClockService.KEY_FONT_SIZE_SP, 20);
        final TextView fontLabel = makeLabel("글자 크기: " + initFont + " sp", 18, Color.LTGRAY);
        final SeekBar fontBar = new SeekBar(this);
        fontBar.setMax(32); // 12..44
        fontBar.setProgress(Math.max(0, initFont - 12));
        fontBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                fontLabel.setText("글자 크기: " + (progress + 12) + " sp");
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        root.addView(fontLabel);
        root.addView(fontBar);

        int initAlpha = prefs.getInt(OverlayClockService.KEY_BG_ALPHA, 140);
        final TextView alphaLabel = makeLabel("배경 불투명도: " + initAlpha + " / 255", 18, Color.LTGRAY);
        final SeekBar alphaBar = new SeekBar(this);
        alphaBar.setMax(255);
        alphaBar.setProgress(initAlpha);
        alphaBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                alphaLabel.setText("배경 불투명도: " + progress + " / 255");
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        root.addView(alphaLabel);
        root.addView(alphaBar);

        Button btnSave = new Button(this);
        btnSave.setText("저장 및 적용");
        btnSave.setTextSize(20);
        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                SharedPreferences.Editor ed = prefs.edit();
                ed.putBoolean(OverlayClockService.KEY_ENABLED, cbEnabled.isChecked());
                ed.putBoolean(OverlayClockService.KEY_FORMAT_24H, cb24h.isChecked());
                ed.putBoolean(OverlayClockService.KEY_SHOW_SECONDS, cbSec.isChecked());
                ed.putBoolean(OverlayClockService.KEY_HIDE_BEFORE_2020, cbHide2015.isChecked());
                ed.putInt(OverlayClockService.KEY_GRAVITY_INDEX, spinnerPos.getSelectedItemPosition());
                ed.putInt(OverlayClockService.KEY_FONT_SIZE_SP, fontBar.getProgress() + 12);
                ed.putInt(OverlayClockService.KEY_BG_ALPHA, alphaBar.getProgress());
                ed.apply();

                Intent svc = new Intent(MainActivity.this, OverlayClockService.class);
                if (cbEnabled.isChecked()) {
                    startService(svc);
                    Toast.makeText(MainActivity.this, "상시 시계를 적용했습니다.", Toast.LENGTH_SHORT).show();
                } else {
                    stopService(svc);
                    Toast.makeText(MainActivity.this, "상시 시계를 껐습니다.", Toast.LENGTH_SHORT).show();
                }
            }
        });
        root.addView(btnSave);

        setContentView(scroll);
    }

    private TextView makeLabel(String text, int sp, int color) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        tv.setPadding(0, 20, 0, 8);
        return tv;
    }

    private CheckBox makeCheck(String text, boolean checked) {
        CheckBox cb = new CheckBox(this);
        cb.setText(text);
        cb.setTextSize(18);
        cb.setTextColor(Color.WHITE);
        cb.setChecked(checked);
        cb.setPadding(0, 12, 0, 12);
        return cb;
    }
}
