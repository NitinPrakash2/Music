package com.relaxify.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.LruCache;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.webkit.WebView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Hardware-accelerated native Android RenderEffect backdrop blur overlay.
 * Samples the live WebView into a downscaled RenderNode (API 31+) and renders
 * iOS-style Liquid Glass floating Bottom Navigation, Search Circle, and Mini-Player.
 */
public class NativeGlassOverlay extends View {
    public interface ActionListener {
        void onAction(String type, String payload);
    }

    private static final float BLUR_SCALE = 0.25f;
    private static final String[] TAB_PATHS = { "/", "/radio", "/artists", "/trends", "/liked" };
    private static final String[] TAB_LABELS = { "Home", "Radio", "Artists", "Trends", "Library" };

    private final WebView webView;
    private final ActionListener listener;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService imgExecutor = Executors.newSingleThreadExecutor();
    private final LruCache<String, Bitmap> thumbCache = new LruCache<>(16);

    private RenderNode ambientNode;
    private Bitmap ambientSourceBitmap = null;

    // UI state synced from React
    private boolean overlayVisible = false;
    private int activeTabIndex = 0;
    private boolean navCollapsed = false;
    private boolean hasTrack = false;
    private String trackTitle = "";
    private String trackChannel = "";
    private String trackThumbUrl = "";
    private Bitmap trackThumbBitmap = null;
    private boolean isPlaying = false;
    private float trackProgress = 0f;
    private int bottomInsetPx = 0;

    // Profile Account Popup state (native RenderEffect blur)
    private boolean accountOpen = false;
    private final RectF accountRect = new RectF();
    private final RectF accountManageRect = new RectF();
    private final RectF accountSignOutRect = new RectF();
    private String accountName = "";
    private String accountEmail = "";

    // Animated values
    private float animatedDropletIdx = 0f;
    private float animatedCollapse = 0f; // 0 = expanded, 1 = collapsed
    private float searchPressScale = 1f;
    private float miniPlayerPressScale = 1f;
    private ValueAnimator dropletAnim;
    private ValueAnimator collapseAnim;

    // Touch tracking
    private int touchTarget = 0; // 0=none, 1=nav, 2=search, 3=mini-bar, 4=mini-play, 5=mini-next
    private float touchStartX = 0f;
    private boolean navDragging = false;

    // Geometry rects
    private final RectF navPillRect = new RectF();
    private final RectF searchCircleRect = new RectF();
    private final RectF miniPlayerRect = new RectF();
    private final RectF miniPlayRect = new RectF();
    private final RectF miniNextRect = new RectF();
    private final RectF dropletRect = new RectF();
    private final Path clipPath = new Path();
    private final Path thumbPath = new Path();
    private final Path iconPath = new Path();

    // Paints
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dropletPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dropletRimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint labelPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint titlePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint subPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint playBtnPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

    private final float dp;

    public NativeGlassOverlay(Context context, WebView webView, ActionListener listener) {
        super(context);
        this.webView = webView;
        this.listener = listener;
        this.dp = getResources().getDisplayMetrics().density;

        setClickable(false);
        setFocusable(false);
        setVisibility(GONE);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ambientNode = new RenderNode("rx_glass_ambient");
            RenderEffect blur = RenderEffect.createBlurEffect(18f * dp * BLUR_SCALE, 18f * dp * BLUR_SCALE, Shader.TileMode.CLAMP);
            ColorMatrix cm = new ColorMatrix();
            cm.setSaturation(1.65f);
            RenderEffect sat = RenderEffect.createColorFilterEffect(new ColorMatrixColorFilter(cm));
            ambientNode.setRenderEffect(RenderEffect.createChainEffect(sat, blur));
        }

        shadowPaint.setStyle(Paint.Style.FILL);
        shadowPaint.setColor(0x55000000);
        shadowPaint.setShadowLayer(12f * dp, 0f, 5f * dp, 0x77000000);

        tintPaint.setStyle(Paint.Style.FILL);
        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(1.0f * dp);

        dropletPaint.setStyle(Paint.Style.FILL);
        dropletRimPaint.setStyle(Paint.Style.STROKE);
        dropletRimPaint.setStrokeWidth(1.0f * dp);
        dropletRimPaint.setColor(0x4DFFFFFF);

        iconPaint.setStyle(Paint.Style.STROKE);
        iconPaint.setStrokeCap(Paint.Cap.ROUND);
        iconPaint.setStrokeJoin(Paint.Join.ROUND);

        iconFillPaint.setStyle(Paint.Style.FILL);

        labelPaint.setTextSize(10f * dp);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        titlePaint.setTextSize(13f * dp);
        titlePaint.setColor(Color.WHITE);
        titlePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        subPaint.setTextSize(11f * dp);
        subPaint.setColor(0x9EFFFFFF);

        progressBgPaint.setColor(0x1EFFFFFF);
        progressFillPaint.setColor(0xCCFFFFFF);
        playBtnPaint.setColor(0x28FFFFFF);

        ViewCompat.setOnApplyWindowInsetsListener(this, (v, insets) -> {
            Insets navBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars());
            bottomInsetPx = navBars.bottom;
            invalidate();
            return insets;
        });
    }

    public void scheduleBackdropCapture() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && ambientNode != null) {
            recordAmbientNode();
        }
        invalidate();
    }

    public void updateState(
            boolean visible,
            String route,
            boolean collapsed,
            boolean hasTrack,
            String title,
            String channel,
            String thumbUrl,
            boolean playing,
            float progress,
            boolean accountOpen,
            float accLeft,
            float accTop,
            float accRight,
            float accBottom,
            String userName,
            String userEmail
    ) {
        mainHandler.post(() -> {
            boolean visChanged = (this.overlayVisible != visible);
            this.overlayVisible = visible;
            setVisibility(visible ? VISIBLE : GONE);
            if (visChanged && visible) {
                recordAmbientNode();
            }

            this.accountOpen = accountOpen;
            if (accountOpen && accRight > accLeft && accBottom > accTop) {
                this.accountRect.set(accLeft * dp, accTop * dp, accRight * dp, accBottom * dp);
            }
            this.accountName = userName != null ? userName : "";
            this.accountEmail = userEmail != null ? userEmail : "";

            int nextIdx = resolveTabIndex(route);
            if (nextIdx != this.activeTabIndex && !navDragging) {
                this.activeTabIndex = nextIdx;
                animateDropletTo(nextIdx);
            }

            if (this.navCollapsed != collapsed) {
                this.navCollapsed = collapsed;
                animateCollapseTo(collapsed ? 1f : 0f);
            }

            this.hasTrack = hasTrack;
            this.trackTitle = title != null ? title : "";
            this.trackChannel = channel != null ? channel : "";
            this.isPlaying = playing;
            this.trackProgress = Math.max(0f, Math.min(1f, progress));

            if (thumbUrl != null && !thumbUrl.isEmpty() && !thumbUrl.equals(this.trackThumbUrl)) {
                this.trackThumbUrl = thumbUrl;
                loadThumbnail(thumbUrl);
            } else if (thumbUrl == null || thumbUrl.isEmpty()) {
                this.trackThumbUrl = "";
                this.trackThumbBitmap = null;
            }

            invalidate();
        });
    }

    private int resolveTabIndex(String route) {
        if (route == null || route.isEmpty() || "/".equals(route) || route.startsWith("/playlist/")) return 0;
        if (route.startsWith("/radio")) return 1;
        if (route.startsWith("/artists")) return 2;
        if (route.startsWith("/trends")) return 3;
        if (route.startsWith("/liked") || route.startsWith("/my-playlist/")) return 4;
        return 0;
    }

    private void animateDropletTo(float target) {
        if (dropletAnim != null) dropletAnim.cancel();
        dropletAnim = ValueAnimator.ofFloat(animatedDropletIdx, target);
        dropletAnim.setDuration(220);
        dropletAnim.setInterpolator(new OvershootInterpolator(0.55f));
        dropletAnim.addUpdateListener(a -> {
            animatedDropletIdx = (float) a.getAnimatedValue();
            invalidate();
        });
        dropletAnim.start();
    }

    private void animateCollapseTo(float target) {
        if (collapseAnim != null) collapseAnim.cancel();
        collapseAnim = ValueAnimator.ofFloat(animatedCollapse, target);
        collapseAnim.setDuration(220);
        collapseAnim.setInterpolator(new OvershootInterpolator(0.45f));
        collapseAnim.addUpdateListener(a -> {
            animatedCollapse = (float) a.getAnimatedValue();
            invalidate();
        });
        collapseAnim.start();
    }

    private void loadThumbnail(String urlStr) {
        Bitmap cached = thumbCache.get(urlStr);
        if (cached != null) {
            trackThumbBitmap = cached;
            ambientSourceBitmap = cached;
            recordAmbientNode();
            invalidate();
            return;
        }
        imgExecutor.execute(() -> {
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
                conn.setConnectTimeout(4000);
                conn.setReadTimeout(4000);
                conn.connect();
                try (InputStream is = conn.getInputStream()) {
                    Bitmap bmp = BitmapFactory.decodeStream(is);
                    if (bmp != null) {
                        thumbCache.put(urlStr, bmp);
                        mainHandler.post(() -> {
                            if (urlStr.equals(trackThumbUrl)) {
                                trackThumbBitmap = bmp;
                                ambientSourceBitmap = bmp;
                                recordAmbientNode();
                                invalidate();
                            }
                        });
                    }
                }
            } catch (Exception ignored) {
            }
        });
    }

    private void recordAmbientNode() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || ambientNode == null) return;
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        int bw = Math.max(1, (int) (w * BLUR_SCALE));
        int bh = Math.max(1, (int) (h * BLUR_SCALE));
        ambientNode.setPosition(0, 0, bw, bh);

        try {
            Canvas rc = ambientNode.beginRecording(bw, bh);
            rc.drawColor(0xFF101218);
            if (ambientSourceBitmap != null && !ambientSourceBitmap.isRecycled()) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                p.setAlpha(215);
                rc.drawBitmap(ambientSourceBitmap, null, new RectF(0, 0, bw, bh), p);
            } else {
                Paint g = new Paint(Paint.ANTI_ALIAS_FLAG);
                g.setShader(new LinearGradient(0, 0, bw, bh, 0xFF263346, 0xFF141820, Shader.TileMode.CLAMP));
                rc.drawRect(0, 0, bw, bh, g);
            }
            ambientNode.endRecording();
        } catch (Exception ignored) {
        }
    }

    private void updateGeometry() {
        float w = getWidth();
        float h = getHeight();
        float marginX = 12f * dp;
        float bottomBase = h - Math.max(12f * dp, bottomInsetPx + 10f * dp);
        float navH = 54f * dp;
        float searchSize = 50f * dp;
        float gap = 10f * dp;

        // Search circle on bottom-right
        searchCircleRect.set(
                w - marginX - searchSize,
                bottomBase - (navH + searchSize) / 2f,
                w - marginX,
                bottomBase - (navH - searchSize) / 2f
        );

        // Nav pill on bottom-left, interpolates width between full and collapsed (116dp)
        float expandedW = w - marginX * 2f - searchSize - gap;
        float collapsedW = 116f * dp;
        float navW = expandedW + (collapsedW - expandedW) * animatedCollapse;
        navPillRect.set(marginX, bottomBase - navH, marginX + navW, bottomBase);

        // Mini-player pill 10dp above nav pill
        float miniH = 54f * dp;
        float miniBottom = navPillRect.top - 10f * dp;
        miniPlayerRect.set(marginX, miniBottom - miniH, w - marginX, miniBottom);

        float playSize = 36f * dp;
        float nextSize = 32f * dp;
        float rightEdge = miniPlayerRect.right - 10f * dp;
        miniNextRect.set(rightEdge - nextSize, miniPlayerRect.centerY() - nextSize / 2f, rightEdge, miniPlayerRect.centerY() + nextSize / 2f);
        miniPlayRect.set(miniNextRect.left - 4f * dp - playSize, miniPlayerRect.centerY() - playSize / 2f, miniNextRect.left - 4f * dp, miniPlayerRect.centerY() + playSize / 2f);
    }

    private void drawGlassPill(Canvas canvas, RectF rect, float radius, float scale) {
        if (rect.width() <= 0 || rect.height() <= 0) return;

        canvas.save();
        if (scale != 1f) {
            canvas.scale(scale, scale, rect.centerX(), rect.centerY());
        }

        clipPath.reset();
        clipPath.addRoundRect(rect, radius, radius, Path.Direction.CW);

        // Soft ambient drop shadow
        canvas.drawRoundRect(rect, radius, radius, shadowPaint);

        // Clipped live blurred WebView backdrop
        canvas.save();
        canvas.clipPath(clipPath);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && canvas.isHardwareAccelerated() && ambientNode != null) {
            if (!ambientNode.hasDisplayList()) {
                recordAmbientNode();
            }
            if (ambientNode.hasDisplayList()) {
                canvas.save();
                canvas.scale(1f / BLUR_SCALE, 1f / BLUR_SCALE);
                canvas.drawRenderNode(ambientNode);
                canvas.restore();
            }
            tintPaint.setShader(new LinearGradient(
                    rect.left, rect.top, rect.left, rect.bottom,
                    0x721C202B, 0x8C10121A, Shader.TileMode.CLAMP
            ));
        } else {
            tintPaint.setShader(new LinearGradient(
                    rect.left, rect.top, rect.left, rect.bottom,
                    0xDB181A22, 0xEB0E1016, Shader.TileMode.CLAMP
            ));
        }
        canvas.drawRect(rect, tintPaint);
        canvas.restore();

        // Top specular rim highlight
        rimPaint.setShader(new LinearGradient(
                rect.left, rect.top, rect.left, rect.bottom,
                0x58FFFFFF, 0x1AFFFFFF, Shader.TileMode.CLAMP
        ));
        canvas.drawRoundRect(rect, radius, radius, rimPaint);
        canvas.restore();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!overlayVisible || getWidth() <= 0 || getHeight() <= 0) return;

        updateGeometry();

        // 1. Mini-Player Pill
        if (hasTrack) {
            drawGlassPill(canvas, miniPlayerRect, 27f * dp, miniPlayerPressScale);
            drawMiniPlayerContents(canvas);
        }

        // 2. Bottom Navigation Pill
        drawGlassPill(canvas, navPillRect, 27f * dp, 1f);
        drawNavContents(canvas);

        // 3. Search Circle
        drawGlassPill(canvas, searchCircleRect, 25f * dp, searchPressScale);
        drawSearchIcon(canvas, searchCircleRect.centerX(), searchCircleRect.centerY());

        // 4. Profile Account Popup (top-right, live RenderEffect blur)
        if (accountOpen && accountRect.width() > 20f * dp && accountRect.height() > 20f * dp) {
            drawGlassPill(canvas, accountRect, 18f * dp, 1f);
            drawAccountPopupContents(canvas);
        }
    }

    private void drawAccountPopupContents(Canvas canvas) {
        float pad = 14f * dp;
        float avatarSize = 38f * dp;
        RectF avRect = new RectF(accountRect.left + pad, accountRect.top + pad, accountRect.left + pad + avatarSize, accountRect.top + pad + avatarSize);

        playBtnPaint.setColor(0x28FFFFFF);
        canvas.drawOval(avRect, playBtnPaint);
        rimPaint.setShader(null);
        rimPaint.setColor(0x48FFFFFF);
        canvas.drawOval(avRect, rimPaint);

        String initial = accountName.isEmpty() ? "U" : accountName.substring(0, 1).toUpperCase();
        labelPaint.setColor(Color.WHITE);
        labelPaint.setTextSize(15f * dp);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(initial, avRect.centerX(), avRect.centerY() + 5.5f * dp, labelPaint);
        labelPaint.setTextSize(10f * dp);

        float textX = avRect.right + 10f * dp;
        float availW = Math.max(0f, accountRect.right - pad - textX);
        CharSequence nameEll = TextUtils.ellipsize(accountName, titlePaint, availW, TextUtils.TruncateAt.END);
        CharSequence emailEll = TextUtils.ellipsize(accountEmail, subPaint, availW, TextUtils.TruncateAt.END);
        canvas.drawText(nameEll, 0, nameEll.length(), textX, avRect.centerY() - 2f * dp, titlePaint);
        canvas.drawText(emailEll, 0, emailEll.length(), textX, avRect.centerY() + 13f * dp, subPaint);

        float divY = avRect.bottom + 12f * dp;
        progressBgPaint.setColor(0x1EFFFFFF);
        canvas.drawLine(accountRect.left + pad, divY, accountRect.right - pad, divY, progressBgPaint);

        float rowH = 38f * dp;
        accountManageRect.set(accountRect.left + 8f * dp, divY + 6f * dp, accountRect.right - 8f * dp, divY + 6f * dp + rowH);
        accountSignOutRect.set(accountRect.left + 8f * dp, accountManageRect.bottom + 2f * dp, accountRect.right - 8f * dp, accountManageRect.bottom + 2f * dp + rowH);

        titlePaint.setTextSize(13f * dp);
        titlePaint.setColor(0xE6FFFFFF);
        canvas.drawText("Manage Account", accountManageRect.left + 12f * dp, accountManageRect.centerY() + 4.5f * dp, titlePaint);
        titlePaint.setColor(0xFFF87171);
        canvas.drawText("Sign Out", accountSignOutRect.left + 12f * dp, accountSignOutRect.centerY() + 4.5f * dp, titlePaint);
        titlePaint.setColor(Color.WHITE);
    }

    private void drawMiniPlayerContents(Canvas canvas) {
        canvas.save();
        if (miniPlayerPressScale != 1f) {
            canvas.scale(miniPlayerPressScale, miniPlayerPressScale, miniPlayerRect.centerX(), miniPlayerRect.centerY());
        }

        // Progress line along bottom
        float pLeft = miniPlayerRect.left + 22f * dp;
        float pRight = miniPlayerRect.right - 22f * dp;
        float pTop = miniPlayerRect.bottom - 2.5f * dp;
        canvas.drawRoundRect(pLeft, pTop, pRight, miniPlayerRect.bottom - 0.5f * dp, 2f * dp, 2f * dp, progressBgPaint);
        if (trackProgress > 0f) {
            canvas.drawRoundRect(pLeft, pTop, pLeft + (pRight - pLeft) * trackProgress, miniPlayerRect.bottom - 0.5f * dp, 2f * dp, 2f * dp, progressFillPaint);
        }

        // Thumbnail
        float thumbSize = 38f * dp;
        float thumbLeft = miniPlayerRect.left + 8f * dp;
        float thumbTop = miniPlayerRect.centerY() - thumbSize / 2f;
        RectF thumbRect = new RectF(thumbLeft, thumbTop, thumbLeft + thumbSize, thumbTop + thumbSize);
        if (trackThumbBitmap != null) {
            canvas.save();
            thumbPath.reset();
            thumbPath.addOval(thumbRect, Path.Direction.CW);
            canvas.clipPath(thumbPath);
            canvas.drawBitmap(trackThumbBitmap, null, thumbRect, bitmapPaint);
            canvas.restore();
        } else {
            canvas.drawOval(thumbRect, playBtnPaint);
        }

        // Text
        float textLeft = thumbRect.right + 10f * dp;
        float textRight = miniPlayRect.left - 8f * dp;
        float availW = Math.max(0f, textRight - textLeft);
        if (availW > 12f * dp) {
            CharSequence titleEll = TextUtils.ellipsize(trackTitle, titlePaint, availW, TextUtils.TruncateAt.END);
            CharSequence subEll = TextUtils.ellipsize(trackChannel, subPaint, availW, TextUtils.TruncateAt.END);
            canvas.drawText(titleEll, 0, titleEll.length(), textLeft, miniPlayerRect.centerY() - 2f * dp, titlePaint);
            canvas.drawText(subEll, 0, subEll.length(), textLeft, miniPlayerRect.centerY() + 13f * dp, subPaint);
        }

        // Play / Pause circle button
        canvas.drawOval(miniPlayRect, playBtnPaint);
        rimPaint.setShader(null);
        rimPaint.setColor(0x40FFFFFF);
        canvas.drawOval(miniPlayRect, rimPaint);
        drawPlayPauseIcon(canvas, miniPlayRect.centerX(), miniPlayRect.centerY(), isPlaying);

        // Next icon
        drawNextIcon(canvas, miniNextRect.centerX(), miniNextRect.centerY());

        canvas.restore();
    }

    private void drawNavContents(Canvas canvas) {
        if (animatedCollapse > 0.7f) {
            // Collapsed single active pill
            float alpha = (animatedCollapse - 0.7f) / 0.3f;
            int a = (int) (255 * Math.min(1f, alpha));
            iconPaint.setColor(Color.argb(a, 255, 255, 255));
            iconFillPaint.setColor(Color.argb(a, 255, 255, 255));
            labelPaint.setColor(Color.argb(a, 255, 255, 255));
            labelPaint.setTextAlign(Paint.Align.LEFT);
            labelPaint.setTextSize(12.5f * dp);

            float cx = navPillRect.left + 26f * dp;
            float cy = navPillRect.centerY();
            drawTabIcon(canvas, activeTabIndex, cx, cy, true);
            canvas.drawText(TAB_LABELS[activeTabIndex], cx + 14f * dp, cy + 4.5f * dp, labelPaint);
            labelPaint.setTextAlign(Paint.Align.CENTER);
            labelPaint.setTextSize(10f * dp);
            return;
        }

        float rowAlpha = Math.max(0f, 1f - animatedCollapse * 2.2f);
        if (rowAlpha <= 0.02f) return;

        float pad = 4f * dp;
        float innerW = navPillRect.width() - pad * 2f;
        float tabW = innerW / 5f;

        // Active Liquid Glass droplet
        float dLeft = navPillRect.left + pad + animatedDropletIdx * tabW;
        dropletRect.set(dLeft, navPillRect.top + pad, dLeft + tabW, navPillRect.bottom - pad);
        float dRad = dropletRect.height() / 2f;
        dropletPaint.setShader(new LinearGradient(
                dropletRect.left, dropletRect.top, dropletRect.left, dropletRect.bottom,
                Color.argb((int) (66 * rowAlpha), 255, 255, 255),
                Color.argb((int) (22 * rowAlpha), 255, 255, 255),
                Shader.TileMode.CLAMP
        ));
        canvas.drawRoundRect(dropletRect, dRad, dRad, dropletPaint);
        dropletRimPaint.setColor(Color.argb((int) (78 * rowAlpha), 255, 255, 255));
        canvas.drawRoundRect(dropletRect, dRad, dRad, dropletRimPaint);

        // Tabs
        for (int i = 0; i < 5; i++) {
            float cx = navPillRect.left + pad + (i + 0.5f) * tabW;
            boolean active = (i == activeTabIndex);
            int cAlpha = (int) ((active ? 255 : 155) * rowAlpha);
            iconPaint.setColor(Color.argb(cAlpha, 255, 255, 255));
            iconFillPaint.setColor(Color.argb(cAlpha, 255, 255, 255));
            labelPaint.setColor(Color.argb(cAlpha, 255, 255, 255));

            drawTabIcon(canvas, i, cx, navPillRect.top + 19f * dp, active);
            canvas.drawText(TAB_LABELS[i], cx, navPillRect.bottom - 9f * dp, labelPaint);
        }
    }

    private void drawTabIcon(Canvas canvas, int idx, float cx, float cy, boolean active) {
        iconPaint.setStrokeWidth((active ? 2.15f : 1.75f) * dp);
        float sizePx = 18f * dp;
        float scale = sizePx / 24f;
        Matrix m = new Matrix();
        m.setScale(scale, scale);
        m.postTranslate(cx - sizePx / 2f, cy - sizePx / 2f);

        iconPath.reset();
        switch (idx) {
            case 0: // Lucide Home
                iconPath.moveTo(3f, 9f);
                iconPath.lineTo(12f, 2f);
                iconPath.lineTo(21f, 9f);
                iconPath.lineTo(21f, 20f);
                iconPath.quadTo(21f, 22f, 19f, 22f);
                iconPath.lineTo(5f, 22f);
                iconPath.quadTo(3f, 22f, 3f, 20f);
                iconPath.close();
                iconPath.moveTo(9f, 22f);
                iconPath.lineTo(9f, 12f);
                iconPath.lineTo(15f, 12f);
                iconPath.lineTo(15f, 22f);
                iconPath.transform(m);
                canvas.drawPath(iconPath, iconPaint);
                break;
            case 1: // Lucide Radio
                canvas.drawCircle(cx, cy, 2.0f * dp, iconFillPaint);
                canvas.drawArc(cx - 5.2f * dp, cy - 5.2f * dp, cx + 5.2f * dp, cy + 5.2f * dp, -45, 90, false, iconPaint);
                canvas.drawArc(cx - 5.2f * dp, cy - 5.2f * dp, cx + 5.2f * dp, cy + 5.2f * dp, 135, 90, false, iconPaint);
                canvas.drawArc(cx - 8.6f * dp, cy - 8.6f * dp, cx + 8.6f * dp, cy + 8.6f * dp, -45, 90, false, iconPaint);
                canvas.drawArc(cx - 8.6f * dp, cy - 8.6f * dp, cx + 8.6f * dp, cy + 8.6f * dp, 135, 90, false, iconPaint);
                break;
            case 2: // Lucide Mic2
                iconPath.moveTo(12f, 2f);
                iconPath.cubicTo(14.5f, 2f, 16.5f, 4f, 16.5f, 6.5f);
                iconPath.cubicTo(16.5f, 9f, 14.5f, 11f, 12f, 11f);
                iconPath.cubicTo(9.5f, 11f, 7.5f, 9f, 7.5f, 6.5f);
                iconPath.cubicTo(7.5f, 4f, 9.5f, 2f, 12f, 2f);
                iconPath.moveTo(5f, 11f);
                iconPath.cubicTo(5f, 15.2f, 8.1f, 18.2f, 12f, 18.2f);
                iconPath.cubicTo(15.9f, 18.2f, 19f, 15.2f, 19f, 11f);
                iconPath.moveTo(12f, 18.2f);
                iconPath.lineTo(12f, 22f);
                iconPath.moveTo(8f, 22f);
                iconPath.lineTo(16f, 22f);
                iconPath.transform(m);
                canvas.drawPath(iconPath, iconPaint);
                break;
            case 3: // Lucide Flame
                iconPath.moveTo(8.5f, 14.5f);
                iconPath.cubicTo(8.5f, 12.2f, 10f, 10.5f, 11f, 9f);
                iconPath.cubicTo(12f, 7.5f, 12.3f, 5.2f, 11.5f, 3f);
                iconPath.cubicTo(15.5f, 5f, 19f, 9.2f, 19f, 14f);
                iconPath.cubicTo(19f, 18.5f, 15.8f, 21.5f, 12f, 21.5f);
                iconPath.cubicTo(8.2f, 21.5f, 5f, 18.5f, 5f, 14f);
                iconPath.cubicTo(5f, 11.5f, 6.2f, 9.2f, 7.8f, 7.8f);
                iconPath.cubicTo(7.4f, 10.2f, 8.5f, 12.2f, 8.5f, 14.5f);
                iconPath.transform(m);
                canvas.drawPath(iconPath, iconPaint);
                break;
            case 4: // Lucide Heart
                iconPath.moveTo(19f, 14f);
                iconPath.cubicTo(20.5f, 12.5f, 22f, 10.8f, 22f, 8.5f);
                iconPath.cubicTo(22f, 5.5f, 19.5f, 3f, 16.5f, 3f);
                iconPath.cubicTo(14.7f, 3f, 13.2f, 3.8f, 12f, 5f);
                iconPath.cubicTo(10.8f, 3.8f, 9.3f, 3f, 7.5f, 3f);
                iconPath.cubicTo(4.5f, 3f, 2f, 5.5f, 2f, 8.5f);
                iconPath.cubicTo(2f, 10.8f, 3.5f, 12.5f, 5f, 14f);
                iconPath.lineTo(12f, 21f);
                iconPath.close();
                iconPath.transform(m);
                canvas.drawPath(iconPath, active ? iconFillPaint : iconPaint);
                break;
        }
    }

    private void drawSearchIcon(Canvas canvas, float cx, float cy) {
        iconPaint.setColor(Color.WHITE);
        iconPaint.setStrokeWidth(2.0f * dp);
        float r = 6.2f * dp;
        canvas.drawCircle(cx - 1.5f * dp, cy - 1.5f * dp, r, iconPaint);
        canvas.drawLine(cx + 3f * dp, cy + 3f * dp, cx + 7.5f * dp, cy + 7.5f * dp, iconPaint);
    }

    private void drawPlayPauseIcon(Canvas canvas, float cx, float cy, boolean playing) {
        iconFillPaint.setColor(Color.WHITE);
        if (playing) {
            float w = 3.2f * dp;
            float h = 11f * dp;
            canvas.drawRoundRect(cx - 4.8f * dp, cy - h / 2f, cx - 4.8f * dp + w, cy + h / 2f, 1.5f * dp, 1.5f * dp, iconFillPaint);
            canvas.drawRoundRect(cx + 1.6f * dp, cy - h / 2f, cx + 1.6f * dp + w, cy + h / 2f, 1.5f * dp, 1.5f * dp, iconFillPaint);
        } else {
            iconPath.reset();
            iconPath.moveTo(cx - 4f * dp, cy - 6.5f * dp);
            iconPath.lineTo(cx + 6.5f * dp, cy);
            iconPath.lineTo(cx - 4f * dp, cy + 6.5f * dp);
            iconPath.close();
            canvas.drawPath(iconPath, iconFillPaint);
        }
    }

    private void drawNextIcon(Canvas canvas, float cx, float cy) {
        iconFillPaint.setColor(0xDCFFFFFF);
        iconPath.reset();
        iconPath.moveTo(cx - 5f * dp, cy - 5.5f * dp);
        iconPath.lineTo(cx + 2.5f * dp, cy);
        iconPath.lineTo(cx - 5f * dp, cy + 5.5f * dp);
        iconPath.close();
        canvas.drawPath(iconPath, iconFillPaint);
        canvas.drawRoundRect(cx + 3.2f * dp, cy - 5.5f * dp, cx + 5.2f * dp, cy + 5.5f * dp, 1f * dp, 1f * dp, iconFillPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!overlayVisible) return false;
        float x = event.getX();
        float y = event.getY();

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touchStartX = x;
                navDragging = false;
                if (accountOpen) {
                    if (accountManageRect.contains(x, y)) {
                        touchTarget = 6;
                        return true;
                    }
                    if (accountSignOutRect.contains(x, y)) {
                        touchTarget = 7;
                        return true;
                    }
                    if (accountRect.contains(x, y)) {
                        touchTarget = 8;
                        return true;
                    }
                    listener.onAction("closeAccount", "");
                    return true;
                }
                if (searchCircleRect.contains(x, y)) {
                    touchTarget = 2;
                    searchPressScale = 0.90f;
                    invalidate();
                    return true;
                }
                if (navPillRect.contains(x, y)) {
                    touchTarget = 1;
                    return true;
                }
                if (hasTrack && miniPlayerRect.contains(x, y)) {
                    if (miniPlayRect.contains(x, y)) {
                        touchTarget = 4;
                    } else if (miniNextRect.contains(x, y)) {
                        touchTarget = 5;
                    } else {
                        touchTarget = 3;
                        miniPlayerPressScale = 0.975f;
                        invalidate();
                    }
                    return true;
                }
                return false;

            case MotionEvent.ACTION_MOVE:
                if (touchTarget == 1 && !navCollapsed) {
                    if (!navDragging && Math.abs(x - touchStartX) > 8f * dp) {
                        navDragging = true;
                    }
                    if (navDragging) {
                        float pad = 4f * dp;
                        float innerW = navPillRect.width() - pad * 2f;
                        float pct = Math.max(0f, Math.min(4f, ((x - navPillRect.left - pad) / innerW) * 5f - 0.5f));
                        animatedDropletIdx = pct;
                        int idx = Math.max(0, Math.min(4, Math.round(pct)));
                        if (idx != activeTabIndex) {
                            activeTabIndex = idx;
                            listener.onAction("nav", TAB_PATHS[idx]);
                        }
                        invalidate();
                    }
                    return true;
                }
                return touchTarget != 0;

            case MotionEvent.ACTION_UP:
                if (touchTarget == 2) {
                    searchPressScale = 1f;
                    invalidate();
                    if (searchCircleRect.contains(x, y)) {
                        listener.onAction("search", "");
                    }
                } else if (touchTarget == 1) {
                    if (navCollapsed) {
                        listener.onAction("expandNav", "");
                    } else if (navDragging) {
                        animateDropletTo(activeTabIndex);
                    } else {
                        float pad = 4f * dp;
                        float innerW = navPillRect.width() - pad * 2f;
                        int idx = Math.max(0, Math.min(4, (int) (((x - navPillRect.left - pad) / innerW) * 5f)));
                        activeTabIndex = idx;
                        animateDropletTo(idx);
                        listener.onAction("nav", TAB_PATHS[idx]);
                    }
                    navDragging = false;
                } else if (touchTarget == 3) {
                    miniPlayerPressScale = 1f;
                    invalidate();
                    if (miniPlayerRect.contains(x, y)) {
                        listener.onAction("openCard", "");
                    }
                } else if (touchTarget == 4) {
                    listener.onAction("togglePlay", "");
                } else if (touchTarget == 5) {
                    listener.onAction("next", "");
                } else if (touchTarget == 6) {
                    listener.onAction("manageAccount", "");
                } else if (touchTarget == 7) {
                    listener.onAction("signOut", "");
                }
                touchTarget = 0;
                return true;

            case MotionEvent.ACTION_CANCEL:
                searchPressScale = 1f;
                miniPlayerPressScale = 1f;
                navDragging = false;
                touchTarget = 0;
                invalidate();
                return true;
        }
        return false;
    }
}
