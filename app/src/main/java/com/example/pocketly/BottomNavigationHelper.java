package com.example.pocketly;

import android.app.Activity;
import android.content.Intent;

import com.google.android.material.bottomnavigation.BottomNavigationView;

/**
 * Thanh điều hướng dưới dùng chung cho 4 màn hình tab.
 *
 * Cách dùng trong onCreate của màn hình tab:
 *     BottomNavigationHelper.setup(this, BottomNavigationHelper.TAB_HISTORY);
 *
 * Trang chủ luôn nằm dưới cùng: từ tab khác bấm Back sẽ quay về Trang chủ.
 */
public final class BottomNavigationHelper {

    public static final int TAB_HOME = 1;
    public static final int TAB_STATISTICS = 2;
    public static final int TAB_HISTORY = 3;
    public static final int TAB_PROFILE = 4;

    private BottomNavigationHelper() {
    }

    public static void setup(Activity activity, int currentTab) {
        BottomNavigationView bottomNav = activity.findViewById(R.id.bottomNav);
        if (bottomNav == null) return;

        // Đánh dấu tab hiện tại TRƯỚC khi gắn listener để không tự mở lại màn hình
        bottomNav.setSelectedItemId(menuIdOf(currentTab));

        bottomNav.setOnItemSelectedListener(item -> {
            int tab = tabOf(item.getItemId());
            if (tab == currentTab) return true;

            openTab(activity, tab, currentTab);
            return false; // giữ tab cũ sáng cho tới khi màn hình mới mở xong
        });
    }

    private static void openTab(Activity activity, int tab, int currentTab) {
        Intent intent;
        if (tab == TAB_STATISTICS) {
            intent = new Intent(activity, StatisticsActivity.class);
        } else if (tab == TAB_HISTORY) {
            intent = new Intent(activity, HistoryActivity.class);
        } else if (tab == TAB_PROFILE) {
            intent = new Intent(activity, ProfileActivity.class);
        } else {
            intent = new Intent(activity, MainActivity.class);
            // Quay về Trang chủ đang mở sẵn, không tạo thêm bản mới
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        activity.startActivity(intent);

        // Đóng màn hình tab hiện tại (trừ Trang chủ) để các tab không chồng lên nhau
        if (currentTab != TAB_HOME) {
            activity.finish();
        }
    }

    private static int menuIdOf(int tab) {
        if (tab == TAB_STATISTICS) return R.id.nav_statistics;
        if (tab == TAB_HISTORY) return R.id.nav_history;
        if (tab == TAB_PROFILE) return R.id.nav_profile;
        return R.id.nav_home;
    }

    private static int tabOf(int menuId) {
        if (menuId == R.id.nav_statistics) return TAB_STATISTICS;
        if (menuId == R.id.nav_history) return TAB_HISTORY;
        if (menuId == R.id.nav_profile) return TAB_PROFILE;
        return TAB_HOME;
    }
}
