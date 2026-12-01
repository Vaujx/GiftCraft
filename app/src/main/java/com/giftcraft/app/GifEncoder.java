package com.giftcraft.app;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Arrays;

/**
 * Tiny dependency-free GIF89a encoder.
 * Uses a fixed 216-colour palette with Floyd-Steinberg dithering and streams
 * every frame straight to the output, so memory use stays low.
 */
public class GifEncoder {
    private static final int HASH_BITS = 14;
    private static final int HASH_SIZE = 1 << HASH_BITS;
    private static final int HASH_MASK = HASH_SIZE - 1;

    private final OutputStream out;
    private final int width, height, delayCs;
    private final boolean loop, dither;
    private boolean started;

    private final byte[] block = new byte[255];
    private int blockLen, cur, curBits, codeSize;
    private final int[] keys = new int[HASH_SIZE];
    private final int[] vals = new int[HASH_SIZE];

    public GifEncoder(OutputStream out, int width, int height, int delayCs, boolean loop, boolean dither) {
        this.out = out;
        this.loop = loop;
        this.dither = dither;
        this.width = width;
        this.height = height;
        this.delayCs = delayCs;
    }

    /** pixels: ARGB ints, length = width * height */
    public void addFrame(int[] pixels) throws IOException {
        if (!started) {
            writeHeader();
            started = true;
        }
        byte[] idx = quantize(pixels);

        // Graphic control extension
        out.write(0x21);
        out.write(0xF9);
        out.write(4);
        out.write(0x04); // disposal: leave in place
        writeShort(delayCs);
        out.write(0);    // transparent index (unused)
        out.write(0);

        // Image descriptor
        out.write(0x2C);
        writeShort(0);
        writeShort(0);
        writeShort(width);
        writeShort(height);
        out.write(0);

        out.write(8); // LZW minimum code size
        lzw(idx);
    }

    public void finish() throws IOException {
        if (started) out.write(0x3B);
        out.flush();
    }

    // ---------------------------------------------------------------- header
    private void writeHeader() throws IOException {
        out.write(new byte[]{'G', 'I', 'F', '8', '9', 'a'});
        writeShort(width);
        writeShort(height);
        out.write(0xF7); // global colour table, 256 entries
        out.write(0);
        out.write(0);
        for (int r = 0; r < 6; r++)
            for (int g = 0; g < 6; g++)
                for (int b = 0; b < 6; b++) {
                    out.write(r * 51);
                    out.write(g * 51);
                    out.write(b * 51);
                }
        for (int i = 216; i < 256; i++) {
            out.write(0);
            out.write(0);
            out.write(0);
        }
        if (!loop) return;
        // Loop forever
        out.write(0x21);
        out.write(0xFF);
        out.write(11);
        out.write(new byte[]{'N', 'E', 'T', 'S', 'C', 'A', 'P', 'E', '2', '.', '0'});
        out.write(3);
        out.write(1);
        writeShort(0);
        out.write(0);
    }

    private void writeShort(int v) throws IOException {
        out.write(v & 0xFF);
        out.write((v >> 8) & 0xFF);
    }

    // ----------------------------------------------------------- quantising
    private static int clamp(int v) {
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }

    private static void spread(int[] r, int[] g, int[] b, int i, int er, int eg, int eb, int k) {
        r[i] += er * k / 16;
        g[i] += eg * k / 16;
        b[i] += eb * k / 16;
    }

    private byte[] quantize(int[] px) {
        final int w = width, h = height, n = w * h;
        int[] r = new int[n], g = new int[n], b = new int[n];
        for (int i = 0; i < n; i++) {
            int p = px[i];
            r[i] = (p >> 16) & 255;
            g[i] = (p >> 8) & 255;
            b[i] = p & 255;
        }
        byte[] o = new byte[n];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                int cr = clamp(r[i]), cg = clamp(g[i]), cb = clamp(b[i]);
                int qr = (cr + 25) / 51, qg = (cg + 25) / 51, qb = (cb + 25) / 51;
                o[i] = (byte) (qr * 36 + qg * 6 + qb);
                int er = cr - qr * 51, eg = cg - qg * 51, eb = cb - qb * 51;
                if (!dither) continue;
                if (x + 1 < w) spread(r, g, b, i + 1, er, eg, eb, 7);
                if (y + 1 < h) {
                    if (x > 0) spread(r, g, b, i + w - 1, er, eg, eb, 3);
                    spread(r, g, b, i + w, er, eg, eb, 5);
                    if (x + 1 < w) spread(r, g, b, i + w + 1, er, eg, eb, 1);
                }
            }
        }
        return o;
    }

    // ------------------------------------------------------------------ LZW
    private void emit(int code) throws IOException {
        cur |= code << curBits;
        curBits += codeSize;
        while (curBits >= 8) {
            block[blockLen++] = (byte) cur;
            cur >>>= 8;
            curBits -= 8;
            if (blockLen == 255) flushBlock();
        }
    }

    private void flushBlock() throws IOException {
        if (blockLen > 0) {
            out.write(blockLen);
            out.write(block, 0, blockLen);
            blockLen = 0;
        }
    }

    private void lzw(byte[] pix) throws IOException {
        final int clear = 256, eof = 257;
        Arrays.fill(keys, -1);
        int next = 258;
        codeSize = 9;
        cur = 0;
        curBits = 0;
        blockLen = 0;

        emit(clear);
        int prefix = pix[0] & 0xFF;
        for (int i = 1; i < pix.length; i++) {
            int c = pix[i] & 0xFF;
            int key = (prefix << 8) | c;
            int h = (key * 0x9E3779B1) >>> (32 - HASH_BITS);
            int found = -1;
            while (keys[h] != -1) {
                if (keys[h] == key) {
                    found = vals[h];
                    break;
                }
                h = (h + 1) & HASH_MASK;
            }
            if (found >= 0) {
                prefix = found;
                continue;
            }
            emit(prefix);
            if (next < 4096) {
                keys[h] = key;
                vals[h] = next++;
                if (next > (1 << codeSize)) codeSize++;
            } else {
                emit(clear);
                Arrays.fill(keys, -1);
                next = 258;
                codeSize = 9;
            }
            prefix = c;
        }
        emit(prefix);
        emit(eof);
        if (curBits > 0) block[blockLen++] = (byte) cur;
        flushBlock();
        out.write(0);
    }
}
