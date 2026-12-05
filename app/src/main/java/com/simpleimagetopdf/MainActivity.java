package com.simpleimagetopdf;

import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.webkit.WebViewAssetLoader;

import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends ComponentActivity {
    private static final String APP_HOST = "appassets.androidplatform.net";

    private WebView webView;
    private ValueCallback<Uri[]> pendingFileCallback;
    private byte[] pendingPdf;
    private ActivityResultLauncher<String[]> imagePicker;
    private ActivityResultLauncher<String> pdfSaver;

    private final WebViewAssetLoader assetLoader = new WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
            .build();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        imagePicker = registerForActivityResult(
                new ActivityResultContracts.OpenMultipleDocuments(),
                this::onImagesSelected
        );
        pdfSaver = registerForActivityResult(
                new ActivityResultContracts.CreateDocument("application/pdf"),
                this::writePendingPdf
        );

        webView = new WebView(this);
        ViewCompat.setOnApplyWindowInsetsListener(webView, (view, windowInsets) -> {
            Insets insets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
            );
            view.setPadding(insets.left, insets.top, insets.right, insets.bottom);
            return windowInsets;
        });
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return assetLoader.shouldInterceptRequest(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return !APP_HOST.equals(request.getUrl().getHost());
            }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(
                    WebView view,
                    ValueCallback<Uri[]> filePathCallback,
                    FileChooserParams fileChooserParams
            ) {
                if (pendingFileCallback != null) {
                    pendingFileCallback.onReceiveValue(null);
                }
                pendingFileCallback = filePathCallback;
                imagePicker.launch(new String[]{"image/*"});
                return true;
            }
        });

        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.getSettings().setAllowFileAccess(false);
        webView.getSettings().setAllowContentAccess(true);
        webView.addJavascriptInterface(new PdfBridge(), "AndroidBridge");
        setContentView(webView);
        ViewCompat.requestApplyInsets(webView);
        webView.loadUrl("https://" + APP_HOST + "/assets/index.html");

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (webView.canGoBack()) {
                    webView.goBack();
                } else {
                    finish();
                }
            }
        });
    }

    private void onImagesSelected(List<Uri> uris) {
        if (pendingFileCallback == null) {
            return;
        }
        Uri[] selectedUris = uris == null ? null : uris.toArray(new Uri[0]);
        pendingFileCallback.onReceiveValue(selectedUris);
        pendingFileCallback = null;
    }

    private void writePendingPdf(Uri uri) {
        byte[] pdfBytes = pendingPdf;
        pendingPdf = null;
        if (uri == null || pdfBytes == null) {
            return;
        }

        try (OutputStream output = getContentResolver().openOutputStream(uri)) {
            if (output == null) {
                throw new IOException("Could not open the selected destination.");
            }
            output.write(pdfBytes);
            Toast.makeText(this, "PDF saved", Toast.LENGTH_SHORT).show();
        } catch (IOException error) {
            Toast.makeText(this, "Could not save the PDF: " + error.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private static String safePdfName(String fileName) {
        String safeName = fileName == null ? "" : fileName.replaceAll("[\\\\/:*?\"<>|]+", "-").trim();
        if (safeName.isEmpty()) {
            safeName = "document.pdf";
        } else if (!safeName.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            safeName += ".pdf";
        }
        return safeName;
    }

    private final class PdfBridge {
        @JavascriptInterface
        public void savePdf(String fileName, String base64Data) {
            final byte[] pdfBytes;
            try {
                pdfBytes = Base64.decode(base64Data, Base64.DEFAULT);
            } catch (IllegalArgumentException error) {
                runOnUiThread(() ->
                        Toast.makeText(MainActivity.this, "The generated PDF data is invalid.", Toast.LENGTH_LONG).show()
                );
                return;
            }

            runOnUiThread(() -> {
                pendingPdf = pdfBytes;
                pdfSaver.launch(safePdfName(fileName));
            });
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
