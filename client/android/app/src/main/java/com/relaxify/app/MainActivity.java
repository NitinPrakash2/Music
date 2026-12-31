package com.relaxify.app;

import android.os.Bundle;
import android.view.ViewGroup;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.FrameLayout;
import androidx.activity.OnBackPressedCallback;
import com.getcapacitor.BridgeActivity;
import org.json.JSONObject;

public class MainActivity extends BridgeActivity {
    private static volatile java.lang.ref.WeakReference<NativeGlassOverlay> glassOverlayRef = null;

    public static NativeGlassOverlay getGlassOverlay() {
        return glassOverlayRef != null ? glassOverlayRef.get() : null;
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(RelaxifyAudioPlugin.class);
        super.onCreate(savedInstanceState);

        if (getBridge() != null && getBridge().getWebView() != null) {
            WebView webView = getBridge().getWebView();
            webView.getSettings().setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);

            if (webView.getParent() instanceof ViewGroup) {
                ViewGroup parent = (ViewGroup) webView.getParent();
                NativeGlassOverlay overlay = new NativeGlassOverlay(this, webView, (type, payload) -> {
                    webView.post(() -> {
                        String safeType = JSONObject.quote(type);
                        String safePayload = JSONObject.quote(payload != null ? payload : "");
                        webView.evaluateJavascript(
                            "window.__rxNativeAction && window.__rxNativeAction(" + safeType + "," + safePayload + ");",
                            null
                        );
                    });
                });
                parent.addView(overlay, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                ));
                glassOverlayRef = new java.lang.ref.WeakReference<>(overlay);
            }
        }

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (getBridge() != null && getBridge().getWebView() != null) {
                    getBridge().getWebView().evaluateJavascript(
                        "(function(){ return Boolean(window.__rxHandleBack && window.__rxHandleBack()); })()",
                        result -> {
                            if (!"true".equals(result)) {
                                // On Home with no open modals/overlays: minimize app cleanly so music keeps playing
                                moveTaskToBack(true);
                            }
                        }
                    );
                } else {
                    moveTaskToBack(true);
                }
            }
        });
    }
}
