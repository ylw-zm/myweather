package com.example.myweather.model;

import com.google.gson.annotations.SerializedName;

import java.util.List;

// 合集
public class Weather {
    public String status;
    public Basic basic;
    public Aqi aqi;
    public Now now;
    public Suggestion suggestion;
    @SerializedName("daily_forecast")
    public List<Forecast> forecastList;
}
