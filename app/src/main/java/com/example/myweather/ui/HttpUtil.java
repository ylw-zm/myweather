package com.example.myweather.ui;

import okhttp3.OkHttpClient;
import okhttp3.Request;

// 进行服务器请求
public class HttpUtil {
    public static void sendOkHttpRequest(String address, okhttp3.Callback callback) {
        OkHttpClient client = new OkHttpClient();
        Request request = new Request.Builder().url(address).build();
        client.newCall(request).enqueue(callback);
    }
}
