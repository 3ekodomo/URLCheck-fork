package com.ekodomo.urlchecker.utilities.wrappers;

import android.content.Context;
import android.net.Uri;

import com.ekodomo.urlchecker.utilities.methods.AndroidUtils;
import com.ekodomo.urlchecker.utilities.methods.StreamUtils;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Utility class to manage loading zips */
public class ZipReader implements Closeable {
    private static final long MAX_STRING_ENTRY_BYTES = 8L * 1024L * 1024L; // 8 MiB
    private static final long MAX_STREAM_ENTRY_BYTES = 32L * 1024L * 1024L; // 32 MiB

    private final ZipFile zip;
    private File cacheFile;

    /** Opens a zip from a uri */
    public ZipReader(Uri uri, Context cntx) throws IOException {
        // copy to temporal file to allow using ZipFile
        cacheFile = new File(cntx.getCacheDir(), "ZipReader");
        try {
            AndroidUtils.copyUri2File(uri, cacheFile, cntx);
            zip = new ZipFile(cacheFile);
        } catch (IOException e) {
            cacheFile.delete();
            cacheFile = null;
            throw e;
        }
    }

    /** Returns the content of file as string */
    public String getFileString(String name) throws IOException {
        ZipEntry entry = zip.getEntry(name);
        if (entry == null) return null;
        try (InputStream in = zip.getInputStream(entry)) {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            copyBounded(in, baos, MAX_STRING_ENTRY_BYTES);
            return baos.toString(StandardCharsets.UTF_8.name());
        }
    }

    /** Return the content of a file as stream */
    public void getFileStream(String name, OutputStream out) throws IOException {
        ZipEntry entry = zip.getEntry(name);
        if (entry == null) throw new IOException("Zip entry not found: " + name);
        try (InputStream in = zip.getInputStream(entry)) {
            copyBounded(in, out, MAX_STREAM_ENTRY_BYTES);
        }
    }

    private static void copyBounded(InputStream in, OutputStream out, long maxBytes) throws IOException {
        byte[] buffer = new byte[8192];
        long total = 0;
        int read;
        while ((read = in.read(buffer)) != -1) {
            total += read;
            if (total > maxBytes) {
                throw new IOException("Backup entry exceeds maximum allowed size");
            }
            out.write(buffer, 0, read);
        }
    }

    /** Returns the list of files from a particular folder */
    public List<String> fileNames(String folder) {
        var fileNames = new ArrayList<String>();
        var zipEntries = zip.entries();
        while (zipEntries.hasMoreElements()) {
            var name = zipEntries.nextElement().getName();
            if (name.startsWith(folder)) fileNames.add(name);
        }
        return fileNames;
    }

    @Override
    public void close() throws IOException {
        if (zip != null) zip.close();
        if (cacheFile != null) cacheFile.delete();
    }
}
