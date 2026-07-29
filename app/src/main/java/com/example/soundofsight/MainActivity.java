package com.example.soundofsight;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.util.Log;
import android.widget.TextView;
import android.widget.ToggleButton;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.label.ImageLabel;
import com.google.mlkit.vision.label.ImageLabeler;
import com.google.mlkit.vision.label.ImageLabeling;
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions;
import com.google.mlkit.vision.objects.DetectedObject;
import com.google.mlkit.vision.objects.ObjectDetection;
import com.google.mlkit.vision.objects.ObjectDetector;
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;

public class MainActivity extends AppCompatActivity implements SensorEventListener {

    private PreviewView viewFinder;
    private TextView objectLabelText;
    private ToggleButton switchMute;
    private ToggleButton switchEmergency;

    private TextToSpeech textToSpeech;
    private ObjectDetector objectDetector;
    private ImageLabeler imageLabeler;
    private Camera camera;

    private SensorManager sensorManager;
    private Sensor lightSensor;

    // Your precise 4-second cooldown
    private static final long COOLDOWN_TIME_MS = 4000;
    private long lastSpokenTime = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        viewFinder = findViewById(R.id.viewFinder);
        objectLabelText = findViewById(R.id.objectLabelText);
        switchMute = findViewById(R.id.switchMute);
        switchEmergency = findViewById(R.id.switchEmergency);

        // Initialize TextToSpeech
        textToSpeech = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                textToSpeech.setLanguage(Locale.US);
            }
        });

        // Initialize ML Kit Dual-Brain Setup
        ObjectDetectorOptions objectOptions = new ObjectDetectorOptions.Builder()
                .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
                .enableClassification()
                .build();
        objectDetector = ObjectDetection.getClient(objectOptions);

        ImageLabelerOptions labelerOptions = new ImageLabelerOptions.Builder()
                .setConfidenceThreshold(0.7f)
                .build();
        imageLabeler = ImageLabeling.getClient(labelerOptions);

        // Initialize Sensor for Flashlight
        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager != null) {
            lightSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT);
        }

        // Check Permissions and Start Camera
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, 10);
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();

                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(viewFinder.getSurfaceProvider());

                ImageAnalysis imageAnalysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build();

                imageAnalysis.setAnalyzer(ContextCompat.getMainExecutor(this), this::processImageProxy);

                cameraProvider.unbindAll();
                // Cleanly bound to 'this' lifecycle
                camera = cameraProvider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageAnalysis);

            } catch (ExecutionException | InterruptedException e) {
                Log.e("CameraX", "Error starting camera", e);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    @androidx.annotation.OptIn(markerClass = androidx.camera.core.ExperimentalGetImage.class)
    private void processImageProxy(ImageProxy imageProxy) {
        if (imageProxy.getImage() == null) {
            imageProxy.close();
            return;
        }

        InputImage image = InputImage.fromMediaImage(imageProxy.getImage(), imageProxy.getImageInfo().getRotationDegrees());
        long now = System.currentTimeMillis();

        // The Dual-Brain ML Logic
        objectDetector.process(image)
                .addOnSuccessListener(detectedObjects -> {
                    imageLabeler.process(image)
                            .addOnSuccessListener(labels -> {

                                boolean objectFound = false;
                                String bestName = "";
                                float bestConfidence = 0.0f;
                                float finalPercentage = 0.0f;

                                // Combine data
                                if (!detectedObjects.isEmpty() && !labels.isEmpty()) {
                                    objectFound = true;
                                    ImageLabel topLabel = labels.get(0);
                                    bestName = topLabel.getText();
                                    bestConfidence = topLabel.getConfidence();

                                    // Calculate proximity percentage (example logic)
                                    DetectedObject obj = detectedObjects.get(0);
                                    float width = obj.getBoundingBox().width();
                                    float height = obj.getBoundingBox().height();
                                    float area = width * height;
                                    finalPercentage = (area / (image.getWidth() * image.getHeight())) * 100f;
                                }

                                // Check UI Toggles
                                boolean isMuted = switchMute.isChecked(); // textOn = "VOICE MUTED"
                                boolean isEmergencyOnly = switchEmergency.isChecked(); // textOn = "EMERGENCY ONLY"

                                if (objectFound && !isMuted) {
                                    objectLabelText.setText(bestName + " (" + (int)finalPercentage + "% close)");

                                    // Cooldown check
                                    if (now - lastSpokenTime > COOLDOWN_TIME_MS) {
                                        if (finalPercentage > 40.0f) {
                                            textToSpeech.speak("Urgent! " + bestName + " very close!", TextToSpeech.QUEUE_FLUSH, null, null);
                                            lastSpokenTime = now;
                                        } else if (finalPercentage > 15.0f && !isEmergencyOnly) {
                                            textToSpeech.speak("Caution, " + bestName + " ahead.", TextToSpeech.QUEUE_FLUSH, null, null);
                                            lastSpokenTime = now;
                                        }
                                    }
                                } else {
                                    objectLabelText.setText("Scanning...");
                                }

                            })
                            .addOnCompleteListener(task -> imageProxy.close()); // CRITICAL: Closes proxy safely
                })
                .addOnFailureListener(e -> imageProxy.close());
    }

    // Auto-Flashlight Logic
    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_LIGHT && camera != null) {
            float lightLevel = event.values[0];
            if (lightLevel < 5.0f) {
                camera.getCameraControl().enableTorch(true);
            } else if (lightLevel > 20.0f) {
                camera.getCameraControl().enableTorch(false);
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}


    @Override
    protected void onResume() {
        super.onResume();
        if (lightSensor != null) {
            sensorManager.registerListener(this, lightSensor, SensorManager.SENSOR_DELAY_NORMAL);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        sensorManager.unregisterListener(this);
    }

    @Override
    protected void onDestroy() {
        if (textToSpeech != null) {
            textToSpeech.stop();
            textToSpeech.shutdown();
        }
        super.onDestroy();
    }
}