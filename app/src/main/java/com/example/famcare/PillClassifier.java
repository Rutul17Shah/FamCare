package com.example.famcare;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import org.tensorflow.lite.Interpreter;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.List;

public class PillClassifier {

    private Interpreter interpreter;
    private List<String> labels;
    private final int imageSize = 180;

    public PillClassifier(Context context) {
        try {
            MappedByteBuffer model = loadModelFile(context, "pill_model.tflite");
            interpreter = new Interpreter(model);
            labels = loadLabels(context);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private MappedByteBuffer loadModelFile(Context context, String filename) throws Exception {
        FileInputStream fileInputStream = new FileInputStream(context.getAssets().openFd(filename).getFileDescriptor());
        FileChannel fileChannel = fileInputStream.getChannel();
        long startOffset = context.getAssets().openFd(filename).getStartOffset();
        long declaredLength = context.getAssets().openFd(filename).getDeclaredLength();
        return fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength);
    }

    private List<String> loadLabels(Context context) throws Exception {
        List<String> labelList = new ArrayList<>();
        BufferedReader reader = new BufferedReader(new InputStreamReader(context.getAssets().open("labels.txt")));
        String line;
        while ((line = reader.readLine()) != null) {
            labelList.add(line);
        }
        reader.close();
        return labelList;
    }

    public String classify(Bitmap bitmap) {
        Bitmap scaledBitmap = Bitmap.createScaledBitmap(bitmap, imageSize, imageSize, false);
        ByteBuffer input = convertBitmapToByteBuffer(scaledBitmap);
        float[][] output = new float[1][labels.size()];
        interpreter.run(input, output);
        int maxIdx = 0;
        float maxProb = 0;
        for (int i = 0; i < labels.size(); i++) {
            if (output[0][i] > maxProb) {
                maxProb = output[0][i];
                maxIdx = i;
            }
        }
        return labels.get(maxIdx);
    }

    private ByteBuffer convertBitmapToByteBuffer(Bitmap bitmap) {
        ByteBuffer buffer = ByteBuffer.allocateDirect(4 * imageSize * imageSize * 3);
        buffer.order(ByteOrder.nativeOrder());

        for (int y = 0; y < imageSize; y++) {
            for (int x = 0; x < imageSize; x++) {
                int pixel = bitmap.getPixel(x, y);
                buffer.putFloat(Color.red(pixel) / 255.0f);
                buffer.putFloat(Color.green(pixel) / 255.0f);
                buffer.putFloat(Color.blue(pixel) / 255.0f);
            }
        }
        return buffer;
    }
}
