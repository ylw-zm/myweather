package com.example.myweather.ui;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import android.os.Bundle;

import com.example.myweather.R;
import com.google.android.material.bottomnavigation.BottomNavigationView;

// 主界面 - 保持不变
public class MainActivity2 extends AppCompatActivity {

    private ViewPager2 viewPager;
    private BottomNavigationView bottomNav;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main2);

        viewPager = findViewById(R.id.view_pager);
        bottomNav = findViewById(R.id.bottom_nav2);

        // 初始化ViewPager2适配器
        FragmentStateAdapter adapter = new FragmentStateAdapter(this) {
            @Override
            public int getItemCount() {
                return 4;       //4个Fragment
            }

            @Override
            public Fragment createFragment(int position) {
                // 根据位置返回对应Fragment
                switch (position){
                    case 0:
                        return new FragmentA();
                    case 1:
                        return new FragmentB();
                    case 2:
                        return new FragmentC();
                    case 3:
                        return new FragmentD();
                    default:
                        return new FragmentA();
                }
            }
        };

        viewPager.setAdapter(adapter);
        viewPager.setUserInputEnabled(true);

        // 底部栏点击切换Fragment
        bottomNav.setOnItemSelectedListener(item -> {
            int position = -1;
            if (item.getItemId()==R.id.menu_a) position = 0;
            else if (item.getItemId()==R.id.menu_b) position = 1;
            else if (item.getItemId()==R.id.menu_c) position = 2;
            else if (item.getItemId()==R.id.menu_d) position = 3;

            if (position != -1){
                viewPager.setCurrentItem(position, true);   //带动画切换
                return true;
            }
            return false;
        });

        // ViewPager2滑动时同步底部栏选中的状态
        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                bottomNav.setSelectedItemId(bottomNav.getMenu().getItem(position).getItemId());
            }
        });
    }
}