package com.disintegration.client;

import java.util.Arrays;
import com.mojang.blaze3d.vertex.VertexConsumer;

public final class DissolveVertexConsumer implements VertexConsumer {
    private static final int INITIAL_CAPACITY = 128;

    private VertexConsumer delegate;
    private float progress;
    private int vertexCount;
    private float minY;
    private float maxY;
    private int currentColor;
    private float currentU;
    private float currentV;
    private int currentUv1U;
    private int currentUv1V;
    private int currentUv2U;
    private int currentUv2V;
    private float currentUv3U;
    private float currentUv3V;
    private boolean currentHasUv3;
    private float currentNormalX;
    private float currentNormalY;
    private float currentNormalZ;
    private float[] positions = new float[INITIAL_CAPACITY * 3];
    private float[] uvs = new float[INITIAL_CAPACITY * 2];
    private float[] uv3s = new float[INITIAL_CAPACITY * 2];
    private float[] normals = new float[INITIAL_CAPACITY * 3];
    private int[] colors = new int[INITIAL_CAPACITY];
    private int[] uv1s = new int[INITIAL_CAPACITY * 2];
    private int[] uv2s = new int[INITIAL_CAPACITY * 2];
    private boolean[] hasUv3 = new boolean[INITIAL_CAPACITY];

    public void begin(VertexConsumer delegate, float progress) {
        this.delegate = delegate;
        this.progress = Math.max(0.0F, Math.min(1.0F, progress));
        this.vertexCount = 0;
        this.minY = Float.POSITIVE_INFINITY;
        this.maxY = Float.NEGATIVE_INFINITY;
        this.currentColor = 0xFFFFFFFF;
        this.currentU = 0.0F;
        this.currentV = 0.0F;
        this.currentUv1U = 0;
        this.currentUv1V = 0;
        this.currentUv2U = 0;
        this.currentUv2V = 0;
        this.currentUv3U = 0.0F;
        this.currentUv3V = 0.0F;
        this.currentHasUv3 = false;
        this.currentNormalX = 0.0F;
        this.currentNormalY = 0.0F;
        this.currentNormalZ = 0.0F;
    }

    public void finish(boolean render) {
        try {
            if (render && this.delegate != null) {
                this.flush();
            }
        } finally {
            this.delegate = null;
            this.vertexCount = 0;
        }
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
        this.ensureCapacity(this.vertexCount + 1);
        int vertex = this.vertexCount++;
        int positionIndex = vertex * 3;
        int uvIndex = vertex * 2;
        this.positions[positionIndex] = x;
        this.positions[positionIndex + 1] = y;
        this.positions[positionIndex + 2] = z;
        this.colors[vertex] = this.currentColor;
        this.uvs[uvIndex] = this.currentU;
        this.uvs[uvIndex + 1] = this.currentV;
        this.uv1s[uvIndex] = this.currentUv1U;
        this.uv1s[uvIndex + 1] = this.currentUv1V;
        this.uv2s[uvIndex] = this.currentUv2U;
        this.uv2s[uvIndex + 1] = this.currentUv2V;
        this.uv3s[uvIndex] = this.currentUv3U;
        this.uv3s[uvIndex + 1] = this.currentUv3V;
        this.hasUv3[vertex] = this.currentHasUv3;
        this.normals[positionIndex] = this.currentNormalX;
        this.normals[positionIndex + 1] = this.currentNormalY;
        this.normals[positionIndex + 2] = this.currentNormalZ;
        this.minY = Math.min(this.minY, y);
        this.maxY = Math.max(this.maxY, y);
        return this;
    }

    @Override
    public VertexConsumer setColor(int red, int green, int blue, int alpha) {
        return this.setColor(
                (alpha & 255) << 24
                        | (red & 255) << 16
                        | (green & 255) << 8
                        | blue & 255
        );
    }

    @Override
    public VertexConsumer setColor(int color) {
        this.currentColor = color;
        if (this.vertexCount > 0) {
            this.colors[this.vertexCount - 1] = color;
        }
        return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
        this.currentU = u;
        this.currentV = v;
        if (this.vertexCount > 0) {
            int uvIndex = (this.vertexCount - 1) * 2;
            this.uvs[uvIndex] = u;
            this.uvs[uvIndex + 1] = v;
        }
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
        this.currentUv1U = u;
        this.currentUv1V = v;
        if (this.vertexCount > 0) {
            int uvIndex = (this.vertexCount - 1) * 2;
            this.uv1s[uvIndex] = u;
            this.uv1s[uvIndex + 1] = v;
        }
        return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
        this.currentUv2U = u;
        this.currentUv2V = v;
        if (this.vertexCount > 0) {
            int uvIndex = (this.vertexCount - 1) * 2;
            this.uv2s[uvIndex] = u;
            this.uv2s[uvIndex + 1] = v;
        }
        return this;
    }

    @Override
    public VertexConsumer setUv3(float u, float v) {
        this.currentUv3U = u;
        this.currentUv3V = v;
        this.currentHasUv3 = true;
        if (this.vertexCount > 0) {
            int uvIndex = (this.vertexCount - 1) * 2;
            this.uv3s[uvIndex] = u;
            this.uv3s[uvIndex + 1] = v;
        }
        return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
        this.currentNormalX = x;
        this.currentNormalY = y;
        this.currentNormalZ = z;
        if (this.vertexCount > 0) {
            int positionIndex = (this.vertexCount - 1) * 3;
            this.normals[positionIndex] = x;
            this.normals[positionIndex + 1] = y;
            this.normals[positionIndex + 2] = z;
        }
        return this;
    }

    @Override
    public VertexConsumer setLineWidth(float width) {
        this.delegate.setLineWidth(width);
        return this;
    }

    private void flush() {
        if (this.vertexCount == 0) {
            return;
        }

        float height = this.maxY - this.minY;
        float inverseHeight = height > 1.0E-5F ? 1.0F / height : 0.0F;
        for (int vertex = 0; vertex < this.vertexCount; vertex++) {
            int positionIndex = vertex * 3;
            int uvIndex = vertex * 2;
            float y = this.positions[positionIndex + 1];
            float bodyHeight = inverseHeight == 0.0F ? 1.0F : clamp((y - this.minY) * inverseHeight);
            float variation = (noise(this.uvs[uvIndex], this.uvs[uvIndex + 1], vertex >> 2) - 0.5F) * 0.14F;
            float distanceFromFront = bodyHeight - this.progress - variation;
            float visibility = this.progress >= 1.0F ? 0.0F : smoothstep(-0.045F, 0.035F, distanceFromFront);
            float edge = this.progress >= 1.0F
                    ? 0.0F
                    : 1.0F - smoothstep(0.01F, 0.095F, Math.abs(distanceFromFront));
            float violet = edge * (noise(this.uvs[uvIndex], this.uvs[uvIndex + 1], (vertex >> 2) + 17) > 0.78F
                    ? 0.24F
                    : 0.035F);

            int argb = this.colors[vertex];
            int alpha = Math.round((argb >>> 24) * visibility);
            int red = mix((argb >>> 16) & 255, 255, edge * 0.92F);
            int green = mix((argb >>> 8) & 255, 237, edge * 0.78F);
            int blue = mix(argb & 255, 177, edge * 0.62F);
            red = mix(red, 219, violet * 0.2F);
            green = mix(green, 183, violet * 0.35F);
            blue = mix(blue, 255, violet * 0.65F);
            int color = alpha << 24 | red << 16 | green << 8 | blue;

            VertexConsumer output = this.delegate.addVertex(
                            this.positions[positionIndex],
                            y,
                            this.positions[positionIndex + 2]
                    )
                    .setColor(color)
                    .setUv(this.uvs[uvIndex], this.uvs[uvIndex + 1])
                    .setUv1(this.uv1s[uvIndex], this.uv1s[uvIndex + 1])
                    .setUv2(this.uv2s[uvIndex], this.uv2s[uvIndex + 1]);
            if (this.hasUv3[vertex]) {
                output.setUv3(this.uv3s[uvIndex], this.uv3s[uvIndex + 1]);
            }
            output.setNormal(this.normals[positionIndex], this.normals[positionIndex + 1], this.normals[positionIndex + 2]);
        }
    }

    private void ensureCapacity(int required) {
        if (required <= this.colors.length) {
            return;
        }

        int capacity = Math.max(required, this.colors.length * 2);
        this.positions = Arrays.copyOf(this.positions, capacity * 3);
        this.uvs = Arrays.copyOf(this.uvs, capacity * 2);
        this.uv3s = Arrays.copyOf(this.uv3s, capacity * 2);
        this.normals = Arrays.copyOf(this.normals, capacity * 3);
        this.colors = Arrays.copyOf(this.colors, capacity);
        this.uv1s = Arrays.copyOf(this.uv1s, capacity * 2);
        this.uv2s = Arrays.copyOf(this.uv2s, capacity * 2);
        this.hasUv3 = Arrays.copyOf(this.hasUv3, capacity);
    }

    private static float noise(float u, float v, int face) {
        int hash = Float.floatToIntBits(u * 31.0F) * 0x45D9F3B;
        hash ^= Float.floatToIntBits(v * 17.0F) + face * 0x9E3779B9;
        hash = (hash ^ (hash >>> 16)) * 0x45D9F3B;
        hash = (hash ^ (hash >>> 16)) * 0x45D9F3B;
        hash ^= hash >>> 16;
        return (hash & 0x00FFFFFF) / 16777215.0F;
    }

    private static float smoothstep(float edge0, float edge1, float value) {
        float amount = clamp((value - edge0) / (edge1 - edge0));
        return amount * amount * (3.0F - 2.0F * amount);
    }

    private static float clamp(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    private static int mix(int from, int to, float amount) {
        return Math.round(from + (to - from) * amount);
    }
}