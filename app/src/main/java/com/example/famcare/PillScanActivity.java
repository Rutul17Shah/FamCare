package com.example.famcare;

import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.util.Size;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.*;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import com.google.common.util.concurrent.ListenableFuture;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;

public class PillScanActivity extends AppCompatActivity {

    private PreviewView previewView;
    private TextView resultText;
    private Button confirmButton, rescanButton;
    private PillClassifier classifier;
    private Executor cameraExecutor;
    private String currentPrediction = "";
    private boolean isScanning = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scan);

        previewView = findViewById(R.id.previewView);
        resultText = findViewById(R.id.resultText);
        confirmButton = findViewById(R.id.confirmButton);
        rescanButton = findViewById(R.id.rescanButton);

        ImageButton backButton = findViewById(R.id.backButton);
        backButton.setOnClickListener(v -> finish());

        classifier = new PillClassifier(this);
        cameraExecutor = ContextCompat.getMainExecutor(this);

        setupButtons();
        startCamera();
    }

    private void setupButtons() {
        confirmButton.setOnClickListener(v -> {
            if (!currentPrediction.isEmpty()) {
                // Return the detected medicine name to MedicineActivity
                Intent resultIntent = new Intent();
                resultIntent.putExtra("scanned_medicine_name", currentPrediction);
                setResult(RESULT_OK, resultIntent);
                finish();
            }
        });

        rescanButton.setOnClickListener(v -> {
            isScanning = true;
            currentPrediction = "";
            resultText.setText("Scanning...");
            confirmButton.setEnabled(false);
        });
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(this);
        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();
                bindCamera(cameraProvider);
            } catch (ExecutionException | InterruptedException e) {
                e.printStackTrace();
            }
        }, cameraExecutor);
    }

    private void bindCamera(@NonNull ProcessCameraProvider cameraProvider) {
        Preview preview = new Preview.Builder().build();
        preview.setSurfaceProvider(previewView.getSurfaceProvider());

        ImageAnalysis imageAnalysis = new ImageAnalysis.Builder()
                .setTargetResolution(new Size(180, 180))
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build();

        imageAnalysis.setAnalyzer(cameraExecutor, imageProxy -> {
            if (isScanning) {
                Bitmap bitmap = BitmapUtils.imageToBitmap(imageProxy);
                String result = classifier.classify(bitmap);

                runOnUiThread(() -> {
                    currentPrediction = result;
                    resultText.setText("Detected: " + result);
                    confirmButton.setEnabled(true);
                    isScanning = false; // Stop continuous scanning
                });
            }
            imageProxy.close();
        });

        CameraSelector cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA;
        cameraProvider.unbindAll();
        cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageAnalysis);
    }
}