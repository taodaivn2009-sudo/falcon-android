package org.community.falcon;
public class Main {
    static { System.load(new java.io.File("build/metadata.so").getAbsolutePath()); }
    public static native byte[] worldInfo(byte[] bytes);
    public static native int probeResources(String path);
    public static native byte[] nativeMetadata(String path);
}
