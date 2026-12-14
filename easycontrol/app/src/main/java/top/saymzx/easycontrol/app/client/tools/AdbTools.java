package top.saymzx.easycontrol.app.client.tools;

import android.hardware.usb.UsbDevice;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import top.saymzx.easycontrol.app.adb.Adb;
import top.saymzx.easycontrol.app.entity.AppData;
import top.saymzx.easycontrol.app.entity.Device;
import top.saymzx.easycontrol.app.entity.MyInterface;
import top.saymzx.easycontrol.app.helper.PublicTools;

public class AdbTools {
    private static final ConcurrentHashMap<String, Adb> allAdbConnect = new ConcurrentHashMap<>();
    public static final ArrayList<Device> devicesList = new ArrayList<>();
    public static final ConcurrentHashMap<String, UsbDevice> usbDevicesList = new ConcurrentHashMap<>();

    // 连接ADB
    public static Adb connectADB(Device device) throws Exception {
        String addressId = device.isLinkDevice() ? device.address : device.address + ":" + device.adbPort;
        Adb adb = allAdbConnect.get(addressId);
        if (adb == null || adb.isClosed()) {
            if (device.isLinkDevice())
                adb = new Adb(usbDevicesList.get(addressId), AppData.keyPair);
            else adb = new Adb(PublicTools.getIp(device.address), device.adbPort, AppData.keyPair);
            Adb existing = allAdbConnect.putIfAbsent(addressId, adb);
            if (existing != null && !existing.isClosed()) {
                adb.close();
                adb = existing;
            } else if (existing != null) {
                // 旧条目已关闭（传输掉线后无人移除），用新 Adb 顶掉，避免新建实例既不入缓存也不关闭导致泄漏
                allAdbConnect.put(addressId, adb);
            }
        }
        return adb;
    }

    public static void runOnceCmd(Device device, String cmd, MyInterface.MyFunctionBoolean handle) {
        new Thread(() -> {
            try {
                Adb adb = connectADB(device);
                adb.runAdbCmd(cmd);
                handle.run(true);
            } catch (Exception ignored) {
                handle.run(false);
            }
        }).start();
    }

    public static void restartOnTcpip(Device device, MyInterface.MyFunctionBoolean handle) {
        new Thread(() -> {
            try {
                Adb adb = connectADB(device);
                String output = adb.restartOnTcpip(5555);
                handle.run(output.contains("restarting"));
            } catch (Exception ignored) {
                handle.run(false);
            }
        }).start();
    }

    // handlePath：开始传输前回调被控机上的最终保存路径（文件名含中文等字符时会被替换成随机名）
    public static void pushFile(Device device, InputStream file, String fileName, MyInterface.MyFunctionInt handleProcess, MyInterface.MyFunctionString handlePath) {
        new Thread(() -> {
            try {
                String tempFileName = fileName;
                Adb adb = connectADB(device);
                // 因为糟糕的ADB，如果使用中文名的话，会崩溃，所以此处使用随机名词
                if (!Pattern.compile("^[a-zA-Z0-9\\(\\)\\-\\_\\[\\]\\.]+$").matcher(tempFileName).matches()) {
                    int dotIndex = tempFileName.lastIndexOf(".");
                    tempFileName = UUID.randomUUID() + (dotIndex == -1 ? "" : tempFileName.substring(dotIndex));
                }
                String remotePath = "/sdcard/Download/Easycontrol/" + tempFileName;
                if (handlePath != null) handlePath.run(remotePath);
                adb.pushFile(file, remotePath, handleProcess);
            } catch (Exception ignored) {
                handleProcess.run(-1);
            }
        }).start();
    }

    // 从被控机拉取文件（同步执行，需由调用方放在子线程中）
    public static void pullFile(Device device, String remotePath, OutputStream file, MyInterface.MyFunctionInt handleProcess) throws Exception {
        Adb adb = connectADB(device);
        // 先取文件大小用于进度显示，取不到就不显示进度
        long totalSize = -1;
        try {
            String size = adb.runAdbCmd("stat -c %s '" + remotePath.replace("'", "'\\''") + "'").trim();
            if (size.matches("\\d+")) totalSize = Long.parseLong(size);
        } catch (Exception ignored) {
        }
        adb.pullFile(remotePath, file, totalSize, handleProcess);
    }

    // ===== 设备在线状态（设备列表圆点）=====
    // 有线设备以 USB 列表为准，网络设备定时探测 ADB 端口是否可达
    public static final ConcurrentHashMap<String, Boolean> onlineMap = new ConcurrentHashMap<>();
    private static boolean scanning = false;

    public static void startOnlineScan(MyInterface.MyFunction onChanged) {
        if (scanning) return;
        scanning = true;
        Thread thread = new Thread(() -> {
            while (scanning) {
                boolean changed = false;
                for (Device device : new ArrayList<>(devicesList)) {
                    boolean online = device.isLinkDevice()
                            ? usbDevicesList.containsKey(device.address)
                            : isPortOpen(device.address, device.adbPort);
                    Boolean old = onlineMap.put(device.uuid, online);
                    if (old == null || old != online) changed = true;
                }
                if (changed) AppData.uiHandler.post(onChanged::run);
                try {
                    Thread.sleep(5000);
                } catch (InterruptedException e) {
                    return;
                }
            }
        });
        thread.setDaemon(true);
        thread.start();
    }

    private static boolean isPortOpen(String address, int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(PublicTools.getIp(address), port), 800);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
