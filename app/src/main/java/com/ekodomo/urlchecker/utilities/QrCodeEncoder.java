package com.ekodomo.urlchecker.utilities;

import android.graphics.Bitmap;
import android.graphics.Color;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Pure-Java ISO/IEC 18004 QR Code encoder (Byte mode, Error Correction Level L, Versions 1..14).
 * Zero external dependencies. Supports UTF-8 payloads up to 458 bytes.
 */
public final class QrCodeEncoder {

    // Total data codewords for Error Correction Level L, versions 1..14
    private static final int[] DATA_CODEWORDS_L = {
            0, 19, 34, 55, 80, 108, 136, 156, 194, 232, 274, 324, 370, 428, 461
    };

    // EC codewords per block for Level L, versions 1..14
    private static final int[] EC_PER_BLOCK_L = {
            0, 7, 10, 15, 20, 26, 18, 20, 24, 30, 18, 20, 24, 26, 30
    };

    // Total number of RS blocks for Level L, versions 1..14
    private static final int[] NUM_BLOCKS_L = {
            0, 1, 1, 1, 1, 1, 2, 2, 2, 2, 4, 4, 4, 4, 4
    };

    // Alignment pattern center positions for versions 1..14
    private static final int[][] ALIGNMENT_POS = {
            {},
            {},
            {6, 18},
            {6, 22},
            {6, 26},
            {6, 30},
            {6, 34},
            {6, 22, 38},
            {6, 24, 42},
            {6, 26, 46},
            {6, 28, 50},
            {6, 30, 54},
            {6, 32, 58},
            {6, 34, 62},
            {6, 26, 46, 66}
    };

    private QrCodeEncoder() {
    }

    /**
     * Encodes text into a crisp black-on-white QR code Bitmap with a 4-module quiet zone.
     *
     * @throws IllegalArgumentException if text is empty or exceeds 458 UTF-8 bytes
     */
    public static Bitmap encodeBitmap(String text, int targetSizePx) {
        boolean[][] matrix = encodeMatrix(text);
        int modules = matrix.length;
        int quiet = 4;
        int totalModules = modules + quiet * 2;
        int scale = Math.max(2, targetSizePx / totalModules);
        int imgSize = totalModules * scale;

        int[] pixels = new int[imgSize * imgSize];
        Arrays.fill(pixels, Color.WHITE);

        for (int y = 0; y < modules; y++) {
            for (int x = 0; x < modules; x++) {
                if (matrix[y][x]) {
                    int px = (x + quiet) * scale;
                    int py = (y + quiet) * scale;
                    for (int dy = 0; dy < scale; dy++) {
                        int rowOffset = (py + dy) * imgSize + px;
                        Arrays.fill(pixels, rowOffset, rowOffset + scale, Color.BLACK);
                    }
                }
            }
        }

        Bitmap bmp = Bitmap.createBitmap(imgSize, imgSize, Bitmap.Config.ARGB_8888);
        bmp.setPixels(pixels, 0, imgSize, 0, 0, imgSize, imgSize);
        return bmp;
    }

    public static boolean[][] encodeMatrix(String text) {
        if (text == null || text.isEmpty()) {
            throw new IllegalArgumentException("Empty payload");
        }
        byte[] payload = text.getBytes(StandardCharsets.UTF_8);

        int version = chooseVersion(payload.length);
        if (version == -1) {
            throw new IllegalArgumentException("URL too long for QR code (" + payload.length + " bytes)");
        }

        byte[] dataCodewords = buildDataCodewords(payload, version);
        byte[] finalCodewords = addErrorCorrectionAndInterleave(dataCodewords, version);

        int size = version * 4 + 17;
        boolean[][] baseModules = new boolean[size][size];
        boolean[][] isFunction = new boolean[size][size];

        drawFunctionPatterns(version, size, baseModules, isFunction);
        drawCodewords(finalCodewords, size, baseModules, isFunction);

        // Evaluate all 8 mask patterns and pick the one with the lowest ISO penalty score
        int bestMask = 0;
        int bestPenalty = Integer.MAX_VALUE;
        boolean[][] bestMatrix = null;

        for (int mask = 0; mask < 8; mask++) {
            boolean[][] candidate = copyMatrix(baseModules);
            applyMask(candidate, isFunction, mask);
            drawFormatBits(candidate, mask);
            int penalty = computePenalty(candidate);
            if (penalty < bestPenalty) {
                bestPenalty = penalty;
                bestMask = mask;
                bestMatrix = candidate;
            }
        }
        if (bestMatrix == null) {
            bestMatrix = baseModules;
            drawFormatBits(bestMatrix, bestMask);
        }
        return bestMatrix;
    }

    private static int chooseVersion(int byteLen) {
        for (int v = 1; v <= 14; v++) {
            int countBits = v <= 9 ? 8 : 16;
            int neededBits = 4 + countBits + byteLen * 8;
            if (neededBits <= DATA_CODEWORDS_L[v] * 8) {
                return v;
            }
        }
        return -1;
    }

    private static byte[] buildDataCodewords(byte[] payload, int version) {
        int capacityBytes = DATA_CODEWORDS_L[version];
        int capacityBits = capacityBytes * 8;
        BitBuffer bb = new BitBuffer();

        // Mode indicator: Byte mode = 0100
        bb.appendBits(0b0100, 4);
        // Character count indicator (8 bits for v1-9, 16 bits for v10-26)
        bb.appendBits(payload.length, version <= 9 ? 8 : 16);
        // Payload bytes
        for (byte b : payload) {
            bb.appendBits(b & 0xFF, 8);
        }
        // Terminator (up to 4 zero bits)
        int terminator = Math.min(4, capacityBits - bb.length);
        bb.appendBits(0, terminator);
        // Pad to byte boundary
        int padBits = (8 - (bb.length % 8)) % 8;
        bb.appendBits(0, padBits);
        // Pad codewords 0xEC, 0x11
        int padIdx = 0;
        while (bb.length < capacityBits) {
            bb.appendBits((padIdx % 2 == 0) ? 0xEC : 0x11, 8);
            padIdx++;
        }
        return bb.toByteArray();
    }

    private static byte[] addErrorCorrectionAndInterleave(byte[] data, int version) {
        int numBlocks = NUM_BLOCKS_L[version];
        int ecLen = EC_PER_BLOCK_L[version];
        int totalData = DATA_CODEWORDS_L[version];
        int shortBlockLen = totalData / numBlocks;
        int numLongBlocks = totalData % numBlocks;
        int numShortBlocks = numBlocks - numLongBlocks;

        byte[][] dataBlocks = new byte[numBlocks][];
        byte[][] ecBlocks = new byte[numBlocks][];
        byte[] rsDivisor = rsComputeDivisor(ecLen);

        int offset = 0;
        for (int i = 0; i < numBlocks; i++) {
            int blockLen = shortBlockLen + (i >= numShortBlocks ? 1 : 0);
            byte[] block = Arrays.copyOfRange(data, offset, offset + blockLen);
            offset += blockLen;
            dataBlocks[i] = block;
            ecBlocks[i] = rsComputeRemainder(block, rsDivisor);
        }

        byte[] out = new byte[totalData + numBlocks * ecLen];
        int outIdx = 0;
        int maxDataLen = shortBlockLen + (numLongBlocks > 0 ? 1 : 0);
        for (int i = 0; i < maxDataLen; i++) {
            for (int b = 0; b < numBlocks; b++) {
                if (i < dataBlocks[b].length) {
                    out[outIdx++] = dataBlocks[b][i];
                }
            }
        }
        for (int i = 0; i < ecLen; i++) {
            for (int b = 0; b < numBlocks; b++) {
                out[outIdx++] = ecBlocks[b][i];
            }
        }
        return out;
    }

    private static byte[] rsComputeDivisor(int degree) {
        byte[] result = new byte[degree];
        result[degree - 1] = 1;
        int root = 1;
        for (int i = 0; i < degree; i++) {
            for (int j = 0; j < degree; j++) {
                result[j] = (byte) gfMultiply(result[j] & 0xFF, root);
                if (j + 1 < degree) {
                    result[j] ^= result[j + 1];
                }
            }
            root = gfMultiply(root, 0x02);
        }
        return result;
    }

    private static byte[] rsComputeRemainder(byte[] data, byte[] divisor) {
        byte[] result = new byte[divisor.length];
        for (byte b : data) {
            int factor = (b ^ result[0]) & 0xFF;
            System.arraycopy(result, 1, result, 0, result.length - 1);
            result[result.length - 1] = 0;
            for (int i = 0; i < divisor.length; i++) {
                result[i] ^= (byte) gfMultiply(divisor[i] & 0xFF, factor);
            }
        }
        return result;
    }

    private static int gfMultiply(int x, int y) {
        int z = 0;
        for (int i = 7; i >= 0; i--) {
            z = (z << 1) ^ ((z >>> 7) * 0x11D);
            z ^= ((y >>> i) & 1) * x;
        }
        return z;
    }

    private static void drawFunctionPatterns(int version, int size, boolean[][] m, boolean[][] fn) {
        // Timing patterns
        for (int i = 0; i < size; i++) {
            setFn(m, fn, 6, i, i % 2 == 0);
            setFn(m, fn, i, 6, i % 2 == 0);
        }

        // Finder patterns + separators
        drawFinder(m, fn, size, 3, 3);
        drawFinder(m, fn, size, size - 4, 3);
        drawFinder(m, fn, size, 3, size - 4);

        // Alignment patterns
        int[] pos = ALIGNMENT_POS[version];
        for (int i = 0; i < pos.length; i++) {
            for (int j = 0; j < pos.length; j++) {
                boolean skipTopLeft = (i == 0 && j == 0);
                boolean skipTopRight = (i == 0 && j == pos.length - 1);
                boolean skipBottomLeft = (i == pos.length - 1 && j == 0);
                if (!skipTopLeft && !skipTopRight && !skipBottomLeft) {
                    drawAlignment(m, fn, pos[j], pos[i]);
                }
            }
        }

        // Reserve format info areas + dark module
        for (int i = 0; i <= 5; i++) setFn(m, fn, 8, i, false);
        setFn(m, fn, 8, 7, false);
        setFn(m, fn, 8, 8, false);
        setFn(m, fn, 7, 8, false);
        for (int i = 0; i <= 5; i++) setFn(m, fn, i, 8, false);
        for (int i = 0; i < 8; i++) setFn(m, fn, size - 1 - i, 8, false);
        for (int i = 0; i < 7; i++) setFn(m, fn, 8, size - 1 - i, false);
        setFn(m, fn, 8, size - 8, true); // Dark module

        // Version info for versions >= 7
        if (version >= 7) {
            int rem = version;
            for (int i = 0; i < 12; i++) {
                rem = (rem << 1) ^ ((rem >>> 11) * 0x1F25);
            }
            int bits = (version << 12) | rem;
            for (int i = 0; i < 18; i++) {
                boolean bit = ((bits >>> i) & 1) != 0;
                int a = size - 11 + (i % 3);
                int b = i / 3;
                setFn(m, fn, a, b, bit);
                setFn(m, fn, b, a, bit);
            }
        }
    }

    private static void drawFinder(boolean[][] m, boolean[][] fn, int size, int cx, int cy) {
        for (int dy = -4; dy <= 4; dy++) {
            for (int dx = -4; dx <= 4; dx++) {
                int x = cx + dx;
                int y = cy + dy;
                if (x >= 0 && x < size && y >= 0 && y < size) {
                    int dist = Math.max(Math.abs(dx), Math.abs(dy));
                    setFn(m, fn, x, y, dist != 2 && dist != 4);
                }
            }
        }
    }

    private static void drawAlignment(boolean[][] m, boolean[][] fn, int cx, int cy) {
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                setFn(m, fn, cx + dx, cy + dy, Math.max(Math.abs(dx), Math.abs(dy)) != 1);
            }
        }
    }

    private static void drawFormatBits(boolean[][] m, int mask) {
        int size = m.length;
        // Error correction level L = 01
        int data = (0b01 << 3) | mask;
        int rem = data;
        for (int i = 0; i < 10; i++) {
            rem = (rem << 1) ^ ((rem >>> 9) * 0x537);
        }
        int bits = ((data << 10) | rem) ^ 0x5412;

        // First copy
        for (int i = 0; i <= 5; i++) m[i][8] = getBit(bits, i);
        m[7][8] = getBit(bits, 6);
        m[8][8] = getBit(bits, 7);
        m[8][7] = getBit(bits, 8);
        for (int i = 9; i < 15; i++) m[8][14 - i] = getBit(bits, i);

        // Second copy
        for (int i = 0; i < 8; i++) m[8][size - 1 - i] = getBit(bits, i);
        for (int i = 8; i < 15; i++) m[size - 15 + i][8] = getBit(bits, i);
        m[size - 8][8] = true;
    }

    private static void drawCodewords(byte[] data, int size, boolean[][] m, boolean[][] fn) {
        int bitIdx = 0;
        int totalBits = data.length * 8;
        for (int right = size - 1; right >= 1; right -= 2) {
            if (right == 6) right = 5;
            boolean upward = ((right + 1) & 2) == 0;
            for (int vert = 0; vert < size; vert++) {
                int y = upward ? size - 1 - vert : vert;
                for (int j = 0; j < 2; j++) {
                    int x = right - j;
                    if (!fn[y][x]) {
                        boolean dark = false;
                        if (bitIdx < totalBits) {
                            dark = ((data[bitIdx >>> 3] >>> (7 - (bitIdx & 7))) & 1) != 0;
                            bitIdx++;
                        }
                        m[y][x] = dark;
                    }
                }
            }
        }
    }

    private static void applyMask(boolean[][] m, boolean[][] fn, int mask) {
        int size = m.length;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (fn[y][x]) continue;
                boolean invert = switch (mask) {
                    case 0 -> (x + y) % 2 == 0;
                    case 1 -> y % 2 == 0;
                    case 2 -> x % 3 == 0;
                    case 3 -> (x + y) % 3 == 0;
                    case 4 -> (x / 3 + y / 2) % 2 == 0;
                    case 5 -> (x * y) % 2 + (x * y) % 3 == 0;
                    case 6 -> ((x * y) % 2 + (x * y) % 3) % 2 == 0;
                    case 7 -> ((x + y) % 2 + (x * y) % 3) % 2 == 0;
                    default -> false;
                };
                if (invert) m[y][x] = !m[y][x];
            }
        }
    }

    private static int computePenalty(boolean[][] m) {
        int size = m.length;
        int penalty = 0;

        // Rule 1: adjacent modules in row/col with same color
        for (int y = 0; y < size; y++) {
            boolean runColor = m[y][0];
            int runLen = 1;
            for (int x = 1; x < size; x++) {
                if (m[y][x] == runColor) {
                    runLen++;
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5);
                    runColor = m[y][x];
                    runLen = 1;
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5);
        }
        for (int x = 0; x < size; x++) {
            boolean runColor = m[0][x];
            int runLen = 1;
            for (int y = 1; y < size; y++) {
                if (m[y][x] == runColor) {
                    runLen++;
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5);
                    runColor = m[y][x];
                    runLen = 1;
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5);
        }

        // Rule 2: 2x2 blocks of same color
        for (int y = 0; y < size - 1; y++) {
            for (int x = 0; x < size - 1; x++) {
                boolean c = m[y][x];
                if (c == m[y][x + 1] && c == m[y + 1][x] && c == m[y + 1][x + 1]) {
                    penalty += 3;
                }
            }
        }

        // Rule 4: balance of dark and light modules
        int dark = 0;
        for (boolean[] row : m) {
            for (boolean cell : row) {
                if (cell) dark++;
            }
        }
        int total = size * size;
        int k = Math.abs(dark * 20 - total * 10) / total;
        penalty += k * 10;

        return penalty;
    }

    private static void setFn(boolean[][] m, boolean[][] fn, int x, int y, boolean dark) {
        m[y][x] = dark;
        fn[y][x] = true;
    }

    private static boolean getBit(int x, int i) {
        return ((x >>> i) & 1) != 0;
    }

    private static boolean[][] copyMatrix(boolean[][] src) {
        boolean[][] dst = new boolean[src.length][];
        for (int i = 0; i < src.length; i++) {
            dst[i] = Arrays.copyOf(src[i], src[i].length);
        }
        return dst;
    }

    private static final class BitBuffer {
        private byte[] buf = new byte[64];
        private int length = 0;

        void appendBits(int val, int len) {
            for (int i = len - 1; i >= 0; i--) {
                int bytePos = length >>> 3;
                if (bytePos >= buf.length) {
                    buf = Arrays.copyOf(buf, buf.length * 2);
                }
                if (((val >>> i) & 1) != 0) {
                    buf[bytePos] |= (byte) (1 << (7 - (length & 7)));
                }
                length++;
            }
        }

        byte[] toByteArray() {
            return Arrays.copyOf(buf, (length + 7) >>> 3);
        }
    }
}
