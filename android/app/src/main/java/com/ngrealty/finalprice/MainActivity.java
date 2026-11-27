package com.ngrealty.finalprice;

import android.content.ContentValues;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.util.Log;
import android.webkit.JavascriptInterface;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getBridge().getWebView().addJavascriptInterface(new PdfDownloadBridge(), "FinalPricePdf");
    }

    private final class PdfDownloadBridge {
        @JavascriptInterface
        public String savePdf(String encodedPdf, String requestedName) {
            android.net.Uri savedUri = null;
            try {
                byte[] pdf = Base64.decode(encodedPdf, Base64.DEFAULT);
                if (pdf.length == 0) throw new IllegalArgumentException("The generated PDF is empty.");
                String fileName = requestedName == null ? "" : requestedName.replaceAll("[^A-Za-z0-9._-]", "-");
                if (fileName.isEmpty()) fileName = "Final-Price-Cost-Estimate.pdf";

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues values = new ContentValues();
                    values.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName);
                    values.put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf");
                    values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Final Price");
                    values.put(MediaStore.MediaColumns.IS_PENDING, 1);
                    savedUri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                    if (savedUri == null) throw new IllegalStateException("Android could not create the PDF file.");

                    try (OutputStream output = getContentResolver().openOutputStream(savedUri)) {
                        if (output == null) throw new IllegalStateException("Android could not open the PDF file.");
                        output.write(pdf);
                    }
                    ContentValues complete = new ContentValues();
                    complete.put(MediaStore.MediaColumns.IS_PENDING, 0);
                    if (getContentResolver().update(savedUri, complete, null, null) != 1) {
                        throw new IllegalStateException("Android could not finish saving the PDF.");
                    }
                } else {
                    File directory = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                    if (directory == null) throw new IllegalStateException("Android storage is unavailable.");
                    File target = new File(directory, fileName);
                    try (FileOutputStream output = new FileOutputStream(target)) {
                        output.write(pdf);
                    }
                }

                String location = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                    ? "PDF saved to Downloads/Final Price"
                    : "PDF saved in app storage";
                runOnUiThread(() -> Toast.makeText(MainActivity.this, location, Toast.LENGTH_LONG).show());
                return "OK";
            } catch (Exception error) {
                if (savedUri != null) getContentResolver().delete(savedUri, null, null);
                Log.e("FinalPricePdf", "Could not save generated PDF", error);
                String message = error.getMessage();
                return message == null ? "Android could not save the PDF." : message;
            }
        }
    }
}
