package com.example.pocketly;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.media.ExifInterface;
import android.net.Uri;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Quản lý ảnh đại diện theo từng user: đọc ảnh từ ContentResolver (content:// URI),
 * thu gọn & xoay đúng EXIF rồi lưu trong bộ nhớ riêng của app để không mất quyền truy cập sau khi khởi động lại.
 */
public final class AvatarHelper {

    private static final int MAX_SIZE_PX = 512;

    private AvatarHelper() {
    }

    public static File getAvatarFile(Context context, int userId) {
        File dir = new File(context.getApplicationContext().getFilesDir(), "avatars");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return new File(dir, "user_" + userId + ".jpg");
    }

    public static boolean hasAvatar(Context context, int userId) {
        File file = getAvatarFile(context, userId);
        return file.exists() && file.length() > 0;
    }

    public static void clear(Context context, int userId) {
        File file = getAvatarFile(context, userId);
        if (file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }

    /** Đọc ảnh từ content:// URI, resize tối đa 512px, sửa xoay EXIF và lưu file JPEG. */
    public static boolean saveFromUri(Context context, int userId, Uri uri) {
        if (context == null || uri == null || userId <= 0) return false;
        File target = getAvatarFile(context, userId);
        File temp = new File(target.getParentFile(), "tmp_" + userId + ".jpg");

        try {
            try (InputStream in = context.getContentResolver().openInputStream(uri);
                 FileOutputStream out = new FileOutputStream(temp)) {
                if (in == null) return false;
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) != -1) {
                    out.write(buf, 0, n);
                }
            }

            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(temp.getAbsolutePath(), bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false;

            int sample = 1;
            int longest = Math.max(bounds.outWidth, bounds.outHeight);
            while (longest / sample > MAX_SIZE_PX * 2) {
                sample *= 2;
            }

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            Bitmap decoded = BitmapFactory.decodeFile(temp.getAbsolutePath(), opts);
            if (decoded == null) return false;

            Bitmap rotated = applyExifRotation(decoded, temp.getAbsolutePath());
            Bitmap scaled = scaleDown(rotated, MAX_SIZE_PX);

            try (FileOutputStream fos = new FileOutputStream(target)) {
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, fos);
            }
            if (scaled != rotated) scaled.recycle();
            if (rotated != decoded) rotated.recycle();
            decoded.recycle();
            return target.exists() && target.length() > 0;
        } catch (Exception e) {
            return false;
        } finally {
            if (temp.exists()) {
                //noinspection ResultOfMethodCallIgnored
                temp.delete();
            }
        }
    }

    /** Hiển thị ảnh đại diện cắt tròn vào ImageView; nếu chưa có thì hiện TextView chữ cái đầu. */
    public static void loadInto(Context context, int userId, ImageView ivAvatar, TextView tvFallback) {
        ivAvatar.setClipToOutline(true);
        ivAvatar.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setOval(0, 0, view.getWidth(), view.getHeight());
            }
        });

        File file = getAvatarFile(context, userId);
        if (file.exists() && file.length() > 0) {
            Bitmap bmp = BitmapFactory.decodeFile(file.getAbsolutePath());
            if (bmp != null) {
                ivAvatar.setImageBitmap(bmp);
                ivAvatar.setVisibility(View.VISIBLE);
                tvFallback.setVisibility(View.GONE);
                return;
            }
        }
        ivAvatar.setImageDrawable(null);
        ivAvatar.setVisibility(View.GONE);
        tvFallback.setVisibility(View.VISIBLE);
    }

    private static Bitmap applyExifRotation(Bitmap src, String path) {
        try {
            ExifInterface exif = new ExifInterface(path);
            int orientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            int degrees = 0;
            if (orientation == ExifInterface.ORIENTATION_ROTATE_90) degrees = 90;
            else if (orientation == ExifInterface.ORIENTATION_ROTATE_180) degrees = 180;
            else if (orientation == ExifInterface.ORIENTATION_ROTATE_270) degrees = 270;
            if (degrees == 0) return src;

            Matrix matrix = new Matrix();
            matrix.postRotate(degrees);
            return Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), matrix, true);
        } catch (Exception e) {
            return src;
        }
    }

    private static Bitmap scaleDown(Bitmap src, int maxEdge) {
        int w = src.getWidth();
        int h = src.getHeight();
        int longest = Math.max(w, h);
        if (longest <= maxEdge) return src;
        float ratio = (float) maxEdge / longest;
        return Bitmap.createScaledBitmap(src, Math.max(1, Math.round(w * ratio)),
                Math.max(1, Math.round(h * ratio)), true);
    }
}
