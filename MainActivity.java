package mx.panelburbujas.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.Manifest;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.media.projection.MediaProjectionManager;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.webkit.ValueCallback;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import android.content.ActivityNotFoundException;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import java.util.Map;
import androidx.webkit.WebViewAssetLoader;
import androidx.webkit.WebViewClientCompat;

public class MainActivity extends ComponentActivity {
    private WebView webView;
    private ValueCallback<Uri[]> fileCallback;
    private ActivityResultLauncher<Intent> filePicker;
    private ActivityResultLauncher<String[]> permissionRequest;
    private ActivityResultLauncher<Intent> screenCaptureRequest;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        configureSystemBars();

        filePicker = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), this::onFilePicked
        );
        permissionRequest = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), this::onPermissionsResult
        );
        screenCaptureRequest = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                String msg = result.getResultCode() == Activity.RESULT_OK
                    ? "Permiso de captura concedido para esta sesión"
                    : "Permiso de captura no concedido";
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
            }
        );

        webView = new WebView(this);
        webView.setBackgroundColor(0xFFE4DDC7);
        setContentView(webView);

        WebViewAssetLoader assetLoader = new WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
            .build();

        webView.setWebViewClient(new WebViewClientCompat() {
            @Override
            public android.webkit.WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return assetLoader.shouldInterceptRequest(request.getUrl());
            }
            @Override
            public android.webkit.WebResourceResponse shouldInterceptRequest(WebView view, String url) {
                return assetLoader.shouldInterceptRequest(Uri.parse(url));
            }
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return !"appassets.androidplatform.net".equals(request.getUrl().getHost());
            }
        });

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setLoadsImagesAutomatically(true);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);

        webView.addJavascriptInterface(new AndroidBridge(), "AndroidPanel");

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                Intent intent = params.createIntent();
                try {
                    filePicker.launch(intent);
                } catch (Exception e) {
                    fileCallback = null;
                    Toast.makeText(MainActivity.this, "No se pudo abrir el selector de imágenes", Toast.LENGTH_SHORT).show();
                    return false;
                }
                return true;
            }
        });

        webView.loadUrl("https://appassets.androidplatform.net/assets/index.html");
    }


    private class AndroidBridge {
        @JavascriptInterface public void openPermissionCenter() {
            runOnUiThread(MainActivity.this::showPermissionCenter);
        }
        @JavascriptInterface public void requestCamera() {
            runOnUiThread(() -> requestRuntimePermission(Manifest.permission.CAMERA, "Cámara"));
        }
        @JavascriptInterface public void requestMicrophone() {
            runOnUiThread(() -> requestRuntimePermission(Manifest.permission.RECORD_AUDIO, "Micrófono"));
        }
        @JavascriptInterface public void requestNotifications() {
            runOnUiThread(() -> {
                if (android.os.Build.VERSION.SDK_INT >= 33) requestRuntimePermission("android.permission.POST_NOTIFICATIONS", "Notificaciones");
                else Toast.makeText(MainActivity.this, "Las notificaciones no requieren este permiso en esta versión de Android", Toast.LENGTH_SHORT).show();
            });
        }
        @JavascriptInterface public void requestScreenCapture() {
            runOnUiThread(() -> {
                MediaProjectionManager manager = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
                screenCaptureRequest.launch(manager.createScreenCaptureIntent());
            });
        }
        @JavascriptInterface public void performAction(String action) {
            runOnUiThread(() -> performNativeAction(action));
        }
        @JavascriptInterface public void setVolume(String percent) {
            runOnUiThread(() -> { try { int p=Math.max(0,Math.min(100,Integer.parseInt(percent))); AudioManager am=(AudioManager)getSystemService(AUDIO_SERVICE); int max=am.getStreamMaxVolume(AudioManager.STREAM_MUSIC); am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(max*p/100f), 0); } catch(Exception e) { Toast.makeText(MainActivity.this,"No se pudo cambiar el volumen",Toast.LENGTH_SHORT).show(); } });
        }
        @JavascriptInterface public void setBrightness(String percent) {
            runOnUiThread(() -> { try { int p=Math.max(1,Math.min(100,Integer.parseInt(percent))); if (!Settings.System.canWrite(MainActivity.this)) { Intent i=new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:"+getPackageName())); startActivity(i); return; } Settings.System.putInt(getContentResolver(),Settings.System.SCREEN_BRIGHTNESS,Math.round(255*p/100f)); } catch(Exception e) { Toast.makeText(MainActivity.this,"No se pudo cambiar el brillo",Toast.LENGTH_SHORT).show(); } });
        }
    }

    private void performNativeAction(String action) {
        try {
            if (action.startsWith("torch:")) {
                boolean enabled=action.endsWith("on");
                if (checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED) { requestRuntimePermission(Manifest.permission.CAMERA,"Cámara para linterna"); return; }
                CameraManager cm=(CameraManager)getSystemService(CAMERA_SERVICE); String[] ids=cm.getCameraIdList();
                if(ids.length>0) cm.setTorchMode(ids[0],enabled);
                return;
            }
            Intent intent=null;
            switch(action) {
                case "camera": intent=new Intent("android.media.action.IMAGE_CAPTURE"); break;
                case "calculator": intent=new Intent(Intent.ACTION_MAIN).addCategory("android.intent.category.APP_CALCULATOR"); break;
                case "wifi": if(android.os.Build.VERSION.SDK_INT>=29) intent=new Intent(Settings.Panel.ACTION_WIFI); else intent=new Intent(Settings.ACTION_WIFI_SETTINGS); break;
                case "bluetooth": intent=new Intent(Settings.ACTION_BLUETOOTH_SETTINGS); break;
                case "airplane": intent=new Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS); break;
                case "mobiledata": intent=new Intent(Settings.ACTION_DATA_ROAMING_SETTINGS); break;
                case "battery": intent=new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS); break;
                case "dnd": intent=new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS); break;
                case "brightnessPermission": intent=new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,Uri.parse("package:"+getPackageName())); break;
                case "voice":
                    if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED) { requestRuntimePermission(Manifest.permission.RECORD_AUDIO,"Micrófono"); return; }
                    Toast.makeText(this,"Permiso de micrófono concedido. La grabadora se añadirá en la siguiente etapa.",Toast.LENGTH_LONG).show(); return;
                case "capture":
                    MediaProjectionManager mgr=(MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE); screenCaptureRequest.launch(mgr.createScreenCaptureIntent()); return;
                case "screenshot": Toast.makeText(this,"La captura integrada se añadirá en la siguiente etapa.",Toast.LENGTH_SHORT).show(); return;
                case "timer": Toast.makeText(this,"Cronómetro integrado en preparación.",Toast.LENGTH_SHORT).show(); return;
                default: Toast.makeText(this,"Esta acción necesita una integración adicional de Android.",Toast.LENGTH_SHORT).show(); return;
            }
            if(intent!=null) startActivity(intent);
        } catch(ActivityNotFoundException e) { Toast.makeText(this,"No se encontró una aplicación compatible.",Toast.LENGTH_SHORT).show(); }
          catch(Exception e) { Toast.makeText(this,"Android no permitió realizar esta acción.",Toast.LENGTH_SHORT).show(); }
    }

    private void showPermissionCenter() {
        String[] options = {
            "Cámara: " + permissionState(Manifest.permission.CAMERA),
            "Micrófono: " + permissionState(Manifest.permission.RECORD_AUDIO),
            "Notificaciones: " + (android.os.Build.VERSION.SDK_INT >= 33 ? permissionState("android.permission.POST_NOTIFICATIONS") : "No requerido"),
            "No molestar (acceso especial)",
            "Modificar ajustes del sistema (brillo)",
            "Capturar pantalla (solo durante esta sesión)"
        };
        new AlertDialog.Builder(this)
            .setTitle("Permisos de Panel de burbujas")
            .setMessage("Elige qué permiso deseas conceder. Android mostrará sus propias pantallas de autorización.")
            .setItems(options, (dialog, which) -> {
                switch (which) {
                    case 0: requestRuntimePermission(Manifest.permission.CAMERA, "Cámara"); break;
                    case 1: requestRuntimePermission(Manifest.permission.RECORD_AUDIO, "Micrófono"); break;
                    case 2:
                        if (android.os.Build.VERSION.SDK_INT >= 33) requestRuntimePermission("android.permission.POST_NOTIFICATIONS", "Notificaciones");
                        else Toast.makeText(this, "No se necesita permiso de notificaciones en esta versión", Toast.LENGTH_SHORT).show();
                        break;
                    case 3:
                        startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)); break;
                    case 4:
                        if (android.os.Build.VERSION.SDK_INT >= 23) {
                            Intent intent = new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + getPackageName()));
                            startActivity(intent);
                        }
                        break;
                    case 5:
                        MediaProjectionManager manager = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
                        screenCaptureRequest.launch(manager.createScreenCaptureIntent()); break;
                }
            })
            .setNegativeButton("Cerrar", null)
            .show();
    }

    private String permissionState(String permission) {
        return checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED ? "Concedido" : "Pendiente";
    }

    private void requestRuntimePermission(String permission, String label) {
        if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Permiso de " + label + " ya concedido", Toast.LENGTH_SHORT).show();
        } else {
            permissionRequest.launch(new String[]{permission});
        }
    }

    private void onPermissionsResult(Map<String, Boolean> result) {
        for (Map.Entry<String, Boolean> entry : result.entrySet()) {
            String label = entry.getKey().contains("CAMERA") ? "Cámara" : entry.getKey().contains("RECORD_AUDIO") ? "Micrófono" : "Notificaciones";
            Toast.makeText(this, entry.getValue() ? "Permiso de " + label + " concedido" : "Permiso de " + label + " denegado", Toast.LENGTH_LONG).show();
        }
    }

    private void onFilePicked(ActivityResult result) {
        if (fileCallback == null) return;
        Uri[] selected = null;
        if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
            Uri uri = result.getData().getData();
            if (uri != null) selected = new Uri[]{uri};
        }
        fileCallback.onReceiveValue(selected);
        fileCallback = null;
    }

    private void configureSystemBars() {
        Window window = getWindow();
        window.setStatusBarColor(0xFFE4DDC7);
        window.setNavigationBarColor(0xFFE4DDC7);
        window.getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        );
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (fileCallback != null) fileCallback.onReceiveValue(null);
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
