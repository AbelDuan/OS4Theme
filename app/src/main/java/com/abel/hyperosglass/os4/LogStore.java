package com.abel.hyperosglass.os4;

import android.content.Context;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.List;

/* JADX INFO: loaded from: classes.dex */
public final class LogStore {
    private static final int TRIM_EVERY = 32;
    private static int sAppendCount;

    private LogStore() {
    }

    public static File file(Context context) {
        return new File(context.getFilesDir(), "hyperos_glass.log");
    }

    public static synchronized void append(Context context, String str) {
        if (str != null) {
            if (str.length() != 0) {
                try {
                    FileOutputStream fileOutputStream = new FileOutputStream(file(context), true);
                    try {
                        fileOutputStream.write(str.getBytes("UTF-8"));
                        if (!str.endsWith("\n")) {
                            fileOutputStream.write(10);
                        }
                        fileOutputStream.flush();
                        close(fileOutputStream);
                    } catch (Throwable unused) {
                        close(fileOutputStream);
                    }
                } catch (Throwable unused2) {
                }
                int i = sAppendCount + 1;
                sAppendCount = i;
                if (i >= TRIM_EVERY) {
                    sAppendCount = 0;
                    try {
                        trim(context);
                    } catch (Throwable unused3) {
                    }
                }
            }
        }
    }

    /* JADX WARN: Bottom block not found for handler: all -> 0x005a */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    private static void trim(android.content.Context r5) throws java.lang.Exception {
        /*
            java.io.File r5 = file(r5)
            boolean r0 = r5.exists()
            if (r0 == 0) goto L5f
            long r0 = r5.length()
            r2 = 524288(0x80000, double:2.590327E-318)
            int r0 = (r0 > r2 ? 1 : (r0 == r2 ? 0 : -1))
            if (r0 > 0) goto L16
            goto L5f
        L16:
            java.io.RandomAccessFile r0 = new java.io.RandomAccessFile
            java.lang.String r1 = "r"
            r0.<init>(r5, r1)
            long r1 = r5.length()     // Catch: java.lang.Throwable -> L5a
            r3 = 262144(0x40000, double:1.295163E-318)
            long r1 = r1 - r3
            r0.seek(r1)     // Catch: java.lang.Throwable -> L5a
            r0.readLine()     // Catch: java.lang.Throwable -> L5a
            long r1 = r5.length()     // Catch: java.lang.Throwable -> L5a
            long r3 = r0.getFilePointer()     // Catch: java.lang.Throwable -> L5a
            long r1 = r1 - r3
            int r1 = (int) r1     // Catch: java.lang.Throwable -> L5a
            byte[] r1 = new byte[r1]     // Catch: java.lang.Throwable -> L5a
            r0.readFully(r1)     // Catch: java.lang.Throwable -> L5a
            java.io.FileOutputStream r2 = new java.io.FileOutputStream     // Catch: java.lang.Throwable -> L5a
            r3 = 0
            r2.<init>(r5, r3)     // Catch: java.lang.Throwable -> L5a
            java.lang.String r5 = "… 日志已自动截断 …\n"
            java.lang.String r3 = "UTF-8"
            byte[] r5 = r5.getBytes(r3)     // Catch: java.lang.Throwable -> L55
            r2.write(r5)     // Catch: java.lang.Throwable -> L55
            r2.write(r1)     // Catch: java.lang.Throwable -> L55
            close(r2)     // Catch: java.lang.Throwable -> L55
            r0.close()     // Catch: java.lang.Throwable -> L54
        L54:
            return
        L55:
            r5 = move-exception
            close(r2)     // Catch: java.lang.Throwable -> L5a
            throw r5     // Catch: java.lang.Throwable -> L5a
        L5a:
            r5 = move-exception
            r0.close()     // Catch: java.lang.Throwable -> L5e
        L5e:
            throw r5
        L5f:
            return
        */
        throw new UnsupportedOperationException("Method not decompiled: com.abel.hyperosglass.os4.LogStore.trim(android.content.Context):void");
    }

    public static synchronized void clear(Context context) {
        try {
            File file = file(context);
            if (file.exists()) {
                file.delete();
            }
        } catch (Throwable unused) {
        }
    }

    public static synchronized List<String> tail(Context context, int i) {
        ArrayList<String> lines = new ArrayList<>();
        File file = file(context);
        if (!file.exists()) {
            return lines;
        }
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
                if (lines.size() > 6000) {
                    lines.remove(0);
                }
            }
        } catch (Throwable th) {
            lines.add("[读取日志失败] " + String.valueOf(th));
        }
        if (lines.size() <= i) {
            return lines;
        }
        return new ArrayList<>(lines.subList(lines.size() - i, lines.size()));
    }

    public static synchronized String readFully(Context context) {
        File file = file(context);
        if (!file.exists()) {
            return "";
        }
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] data = new byte[(int) file.length()];
            int read = in.read(data);
            if (read < 0) {
                read = 0;
            }
            return new String(data, 0, read, "UTF-8");
        } catch (Throwable th) {
            return "[读取失败] " + String.valueOf(th);
        }
    }

    private static void close(FileOutputStream fileOutputStream) {
        if (fileOutputStream != null) {
            try {
                fileOutputStream.close();
            } catch (Throwable unused) {
            }
        }
    }
}
