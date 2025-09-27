package com.example.myweather.ui;

import androidx.appcompat.app.AppCompatActivity;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.preference.PreferenceManager;

import com.example.myweather.R;

public class ChooseArea extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_choose_area);
//        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
//        if (prefs.getString("weather", null) != null) {
//            Intent intent = new Intent(this, MainActivity2.class);
//            startActivity(intent);
//            finish();
//        }
    }
    @Override
    public void onBackPressed() {
        ChooseAreaFragment fragment = (ChooseAreaFragment) getSupportFragmentManager()
                .findFragmentById(R.id.choose_area_fragment);

        if (fragment != null && fragment.handleBackPressed()) {
            // Fragment已经处理了返回操作
        } else {
            // Fragment没有处理返回操作，直接结束活动
            setResult(Activity.RESULT_CANCELED);
            super.onBackPressed();
        }
    }
}