# Pocketly

Ứng dụng quản lý thu chi cá nhân, đồ án cuối kì môn Lập trình di động.

- **Công nghệ:** Java + XML, SQLite, Intent, Session (SharedPreferences)
- **Thiết kế:** Figma FinSight (link trong file phân công)
- **Nhánh:** `main` = bản ổn định để nộp, `dev` = gộp code hằng ngày, `feature/<tên>-<việc>` = nhánh riêng của từng người

## Bắt đầu làm một đầu việc

```
git checkout dev
git pull
git checkout -b feature/<tên>-<việc>
```

Làm xong: `git pull origin dev`, sửa xung đột nếu có, đẩy nhánh lên rồi tạo Pull Request vào `dev`.

## Dùng giao diện chung

Không tự gõ mã màu hay cỡ chữ trong layout. Dùng các tài nguyên có sẵn:

| Cần | Dùng |
|---|---|
| Màu | `@color/primary_300` (xanh chính), `@color/grey_900` (chữ chính), `@color/grey_500` (chữ phụ), `@color/success_300` (thu), `@color/error_300` (chi), `@color/warning_300` (cảnh báo 80%) |
| Chữ | `style="@style/Text.H5"` tiêu đề màn hình, `Text.H6` tiêu đề mục, `Text.Body`, `Text.Small` nội dung, `Text.XSmall` ngày tháng, `Text.Income` / `Text.Expense` số tiền thu / chi |
| Nút | `<Button>` là nút chính; `style="@style/Widget.Pocketly.Button.Outline"` nút viền; `Widget.Pocketly.Button.Soft` nút nhỏ nền nhạt; `Widget.Pocketly.Button.Text` nút chữ |
| Thẻ | `MaterialCardView` (tự có bo góc + bóng nhẹ) hoặc `android:background="@drawable/bg_card"` |
| Font | Cả app dùng Inter (`res/font/inter_regular`, `inter_medium`, `inter_semibold`), đã gắn sẵn trong các style `Text.*`. Dùng style là có Inter, không cần đặt `fontFamily` |
| Ô nhập | `TextInputLayout` + `TextInputEditText` (tự có viền bo góc) |
| Chip lọc | `ChipGroup` + `Chip` (tự đổi màu khi chọn) |
| Nền | `@drawable/bg_screen` nền màn hình giống Figma Homepage (2 đốm xanh: trên phải + giữa trái), `@drawable/bg_screen_top` giống Figma History (1 đốm trên phải, dưới trắng — hợp với màn danh sách dài), `bg_balance_card` thẻ số dư, `bg_search` ô tìm kiếm, `bg_icon_circle` nền tròn sau icon, `bg_section_header` dải "Hôm nay", `bg_bottom_sheet` bảng lọc |

## Lớp dùng chung

| Lớp | Dùng để |
|---|---|
| `Session` | `Session.getUserId(this)` lấy id người đang đăng nhập (-1 là chưa đăng nhập); `getUsername`, `getEmail`, `saveLogin`, `logout` |
| `Money` | `Money.format(1500000)` ra `1.500.000 ₫`; `Money.formatSigned(-50000)` ra `-50.000 ₫` |
| `BottomNavigationHelper` | Thanh điều hướng dưới cho 4 màn tab |

## Thêm thanh điều hướng vào màn hình tab

Layout (gốc là `LinearLayout` dọc, có `android:fitsSystemWindows="true"`), đặt ở cuối:

```xml
<include layout="@layout/view_bottom_nav" />
```

Trong `onCreate`:

```java
BottomNavigationHelper.setup(this, BottomNavigationHelper.TAB_HISTORY);
```

Các màn `StatisticsActivity`, `HistoryActivity`, `ProfileActivity` đã có khung sẵn, người phụ trách viết tiếp vào đó.

## Đăng nhập

- Mở app: `SplashActivity` → chưa đăng nhập thì `LoginActivity`, đã đăng nhập thì `MainActivity`.
- Lấy id người dùng trong mọi câu truy vấn bằng `Session.getUserId(this)`. Mỗi bảng đều có cột `user_id`, nhớ lọc theo cột này để tài khoản này không thấy dữ liệu của tài khoản khác.
- Đăng ký xong, `UserRepository` tự gọi `DatabaseHelper.seedDefaultData` để tạo ví Tiền mặt và danh mục mẫu.
- Mật khẩu lưu dạng băm SHA-256 (`UserRepository.hashPassword`), không lưu nguyên văn.

## Khoá ứng dụng và nhắc nhở

- Bật trong **Cá nhân → Cài đặt**. Mã PIN và giờ nhắc lưu trong `Session`.
- Đầu `MainActivity.onCreate` có hai đoạn kiểm tra: chưa đăng nhập thì về Đăng nhập, bật PIN thì hỏi PIN. **Không xoá hai đoạn này** khi sửa Trang chủ.

## Lưu ý về màn hình (Android 15 trở lên)

App tràn viền (vẽ dưới thanh trạng thái). Gốc của mỗi layout cần `android:fitsSystemWindows="true"` để nội dung không bị thanh trạng thái che.
