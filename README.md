# Pocketly

Ứng dụng quản lý thu chi cá nhân, chạy offline. Đồ án cuối kỳ môn Lập trình di động.

- **Công nghệ:** Java + XML, SQLite, Intent, `Session` (SharedPreferences), Firebase Firestore (chỉ dùng cho sao lưu)
- **Android:** minSdk 26, targetSdk 37
- **Thiết kế:** Figma FinSight, font Inter

## Nhóm

| Thành viên | Phụ trách |
|---|---|
| Quân (trưởng nhóm) | Giao diện chung, Session, điều hướng, đăng nhập/đăng ký, cá nhân, cài đặt, khoá PIN, nhắc nhở |
| Hải | Database, danh mục, ví, ngân sách, cảnh báo 80%/100%, sao lưu |
| Thiện | Thêm/sửa/xoá giao dịch, ảnh hoá đơn, lịch sử, tìm kiếm và lọc, giao dịch định kỳ |
| Phúc | Trang chủ, biểu đồ, mục tiêu tiết kiệm, xuất báo cáo |

## Chạy app

1. Clone repo, mở bằng Android Studio.
2. Chọn nhánh `dev` (bản mới nhất) hoặc `main` (bản ổn định).
3. Bấm **Run**.

## Quy trình Git

- `main`: bản ổn định để nộp, chỉ cập nhật qua Pull Request từ `dev`.
- `dev`: nơi gộp code hằng ngày.
- `feature/<tên>-<việc>`: nhánh riêng cho từng việc.

```
git checkout dev
git pull origin dev
git checkout -b feature/<tên>-<việc>
```

Làm xong: `git pull origin dev` để cập nhật và sửa conflict, push nhánh, rồi mở Pull Request **vào `dev`**.

## Database

File `pocketly.db`, tạo trong `DatabaseHelper`. Gồm 7 bảng: `users`, `wallets`, `categories`, `transactions`, `budgets`, `recurring`, `saving_goals`.

- Bảng nào cũng có cột `user_id`. Truy vấn luôn lọc theo `Session.getUserId(this)`.
- Tiền lưu `INTEGER` (đồng). Ngày lưu dạng `yyyy-MM-dd`, tháng dạng `yyyy-MM`.
- Số dư ví không lưu, mà tính bằng số dư ban đầu cộng thu, trừ chi.
- Mật khẩu lưu dạng băm SHA-256.

## Lớp dùng chung

| Lớp | Dùng để |
|---|---|
| `Session` | `getUserId` (-1 nếu chưa đăng nhập), `getUsername`, `getEmail`, `saveLogin`, `logout`; cài đặt PIN và giờ nhắc |
| `Money` | `format(1500000)` → `1.500.000 ₫`; `formatSigned(-50000)` → `-50.000 ₫` |
| `BottomNavigationHelper` | Thanh điều hướng 4 tab: `setup(this, BottomNavigationHelper.TAB_HOME)` |

## Quy ước giao diện

Không tự gõ mã màu, cỡ chữ hay font trong layout. Dùng tài nguyên có sẵn:

| Cần | Dùng |
|---|---|
| Màu | `primary_300` (xanh chính), `grey_900` (chữ chính), `grey_500` (chữ phụ), `success_300` (thu), `error_300` (chi), `warning_300` (cảnh báo) |
| Chữ | `Text.H5` tiêu đề màn hình, `Text.H6` tiêu đề mục, `Text.Body`, `Text.Small`, `Text.XSmall`, `Text.Income` / `Text.Expense` (đã kèm font Inter) |
| Nút | `<Button>` nút chính; `Widget.Pocketly.Button.Outline`, `.Soft`, `.Text` |
| Thẻ, ô nhập, chip | `MaterialCardView`, `TextInputLayout`, `Chip`: đã có style mặc định |
| Nền màn hình | `bg_screen` (2 đốm xanh), `bg_screen_top` (1 đốm, cho màn danh sách dài) |

Mỗi màn hình:
- Gốc layout có `android:fitsSystemWindows="true"`, vì app vẽ tràn dưới thanh trạng thái.
- Màn tab đặt `<include layout="@layout/view_bottom_nav" />` ở cuối layout.

## Lưu ý khi sửa code

- Luồng mở app: `SplashActivity` → `LoginActivity` (chưa đăng nhập) hoặc `MainActivity`.
- Đầu `MainActivity.onCreate` có 2 đoạn kiểm tra đăng nhập và mã PIN. **Không xoá.**
- Thêm string vào khu vực của mình trong `strings.xml`, không dồn hết vào cuối file, để tránh conflict.
