package top.saymzx.easycontrol.app.helper;

import android.app.Activity;
import android.app.Dialog;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.util.Pair;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.MimeTypeMap;
import android.widget.BaseAdapter;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Random;

import top.saymzx.easycontrol.app.DeviceDetailActivity;
import top.saymzx.easycontrol.app.R;
import top.saymzx.easycontrol.app.client.Client;
import top.saymzx.easycontrol.app.client.tools.AdbTools;
import top.saymzx.easycontrol.app.databinding.ItemDevicesItemBinding;
import top.saymzx.easycontrol.app.databinding.ItemLoadingBinding;
import top.saymzx.easycontrol.app.databinding.ItemSetDeviceBinding;
import top.saymzx.easycontrol.app.entity.AppData;
import top.saymzx.easycontrol.app.entity.Device;

public class DeviceListAdapter extends BaseAdapter {

    private final Context context;
    private Device sendFileDevice;
    private static final int[] colors = {R.color.color1, R.color.color2, R.color.color3, R.color.color4, R.color.color5, R.color.color6, R.color.color7, R.color.color8, R.color.color9};
    private static final int[] onColors = {R.color.onColor1, R.color.onColor2, R.color.onColor3, R.color.onColor4, R.color.onColor5, R.color.onColor6, R.color.onColor7, R.color.onColor8, R.color.onColor9};

    // 生成随机数
    private final Random random = new Random();

    public DeviceListAdapter(Context c) {
        queryDevices();
        context = c;
        // 定时探测设备在线状态，状态变化时刷新列表
        AdbTools.startOnlineScan(this::notifyDataSetChanged);
    }

    @Override
    public int getCount() {
        return AdbTools.devicesList.size();
    }

    @Override
    public Object getItem(int i) {
        return null;
    }

    @Override
    public long getItemId(int i) {
        return 0;
    }

    @Override
    public View getView(int i, View view, ViewGroup viewGroup) {
        if (view == null) {
            ItemDevicesItemBinding devicesItemBinding = ItemDevicesItemBinding.inflate(LayoutInflater.from(context));
            view = devicesItemBinding.getRoot();
            view.setTag(devicesItemBinding);
        }
        // 获取设备
        Device device = AdbTools.devicesList.get(i);
        ItemDevicesItemBinding devicesItemBinding = (ItemDevicesItemBinding) view.getTag();
        // 设置卡片值
        int colorInt = random.nextInt(8);
        devicesItemBinding.deviceIconBackground.setBackgroundTintList(ColorStateList.valueOf(context.getResources().getColor(colors[colorInt])));
        devicesItemBinding.deviceIcon.setImageTintList(ColorStateList.valueOf(context.getResources().getColor(onColors[colorInt])));
        devicesItemBinding.deviceIcon.setImageResource(device.isNetworkDevice() ? R.drawable.wifi : R.drawable.link);
        // 网络设备显示IP地址，有线设备显示连接类型
        devicesItemBinding.deviceType.setText(device.isNetworkDevice() ? device.address : context.getString(R.string.main_device_type_link));
        devicesItemBinding.deviceName.setText(device.name);
        // 在线状态：在线显示绿色圆点，离线（含尚未探测到）显示叉
        Boolean online = AdbTools.onlineMap.get(device.uuid);
        boolean isOnline = online != null && online;
        devicesItemBinding.deviceStatusRing.setVisibility(isOnline ? View.VISIBLE : View.GONE);
        devicesItemBinding.deviceStatusDot.setVisibility(isOnline ? View.VISIBLE : View.GONE);
        devicesItemBinding.deviceStatusDot.setBackgroundTintList(ColorStateList.valueOf(context.getResources().getColor(R.color.online)));
        devicesItemBinding.deviceStatusOff.setVisibility(isOnline ? View.GONE : View.VISIBLE);
        devicesItemBinding.deviceStatusOff.setImageTintList(ColorStateList.valueOf(context.getResources().getColor(R.color.offline)));
        // 单击事件
        devicesItemBinding.getRoot().setOnClickListener(v -> Client.startDevice(device));
        // 长按事件
        devicesItemBinding.getRoot().setOnLongClickListener(v -> {
            onLongClickCard(device);
            return true;
        });
        return view;
    }

    // 卡片长按事件
    private void onLongClickCard(Device device) {
        ItemSetDeviceBinding itemSetDeviceBinding = ItemSetDeviceBinding.inflate(LayoutInflater.from(context));
        Dialog dialog = ViewTools.createDialog(context, true, itemSetDeviceBinding.getRoot());
        // 有线设备
        itemSetDeviceBinding.buttonStartWireless.setVisibility(device.isLinkDevice() ? View.VISIBLE : View.GONE);
        // 设置监听
        itemSetDeviceBinding.buttonStartWireless.setOnClickListener(v -> {
            dialog.cancel();
            restartWireless(device);
        });
        itemSetDeviceBinding.buttonRecover.setOnClickListener(v -> {
            dialog.cancel();
            reset(device);
        });
        itemSetDeviceBinding.buttonChange.setOnClickListener(v -> {
            dialog.cancel();
            Intent intent = new Intent(context, DeviceDetailActivity.class);
            intent.putExtra("uuid", device.uuid);
            context.startActivity(intent);
        });
        itemSetDeviceBinding.buttonDelete.setOnClickListener(v -> {
            AppData.dbHelper.delete(device);
            update();
            dialog.cancel();
        });
        dialog.show();
        itemSetDeviceBinding.buttonPushFile.setOnClickListener(v -> {
            dialog.cancel();
            sendFileDevice = device;
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.setType("*/*");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, false);
            ((Activity) context).startActivityForResult(intent, 1);
        });
        itemSetDeviceBinding.buttonPullFile.setOnClickListener(v -> {
            dialog.cancel();
            showPullDialog(device);
        });
    }

    // 接收文件：浏览被控机文件，选中后拉取到本机
    private void showPullDialog(Device device) {
        new RemoteFileDialog(context, device, path -> pullFile(device, path)).show();
    }

    private void pullFile(Device device, String remotePath) {
        Pair<ItemLoadingBinding, Dialog> loading = ViewTools.createLoading(context);
        loading.second.show();
        new Thread(() -> {
            String name = remotePath.substring(remotePath.lastIndexOf('/') + 1);
            LocalTarget target = null;
            String error = null;
            try {
                if (name.isEmpty()) throw new IOException("bad file name");
                target = createLocalTarget(name);
                AdbTools.pullFile(device, remotePath, target.stream, process -> AppData.uiHandler.post(() -> {
                    if (process >= 0 && process < 100) loading.first.text.setText(process + " %");
                }));
            } catch (Exception e) {
                error = e.getMessage() == null ? e.toString() : e.getMessage();
            } finally {
                if (target != null) try {
                    target.stream.close();
                } catch (Exception ignored) {
                }
            }
            final LocalTarget finalTarget = target;
            final String finalName = name;
            final String finalError = error;
            AppData.uiHandler.post(() -> {
                ViewTools.dismiss(loading.second);
                if (finalError != null || finalTarget == null) {
                    Toast.makeText(context, context.getString(R.string.toast_pull_failed, finalError == null ? "" : finalError), Toast.LENGTH_LONG).show();
                    return;
                }
                showPullSuccessDialog(finalName, finalTarget);
            });
        }).start();
    }

    // 接收完成：显示本地路径，并询问是否打开文件浏览器查看
    private void showPullSuccessDialog(String name, LocalTarget target) {
        AlertDialog.Builder builder = new AlertDialog.Builder(context)
                .setTitle(context.getString(R.string.dialog_pull_success_title))
                .setMessage(context.getString(R.string.dialog_pull_success_message, name, target.path))
                .setPositiveButton(context.getString(R.string.dialog_pull_open_folder), (d, w) -> openFolder(target.folderDocumentId))
                .setNegativeButton(android.R.string.cancel, null);
        if (target.uri != null)
            builder.setNeutralButton(context.getString(R.string.dialog_pull_open_file), (d, w) -> openFile(target.uri, name));
        builder.show();
    }

    // 打开所在文件夹：用系统文件选择器(SAF)定位到该目录
    private void openFolder(String documentId) {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI,
                        DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", documentId));
            context.startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(context, context.getString(R.string.toast_no_browser), Toast.LENGTH_SHORT).show();
        }
    }

    private void openFile(Uri uri, String name) {
        try {
            int dot = name.lastIndexOf('.');
            String mime = dot >= 0 ? MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substring(dot + 1).toLowerCase(Locale.US)) : null;
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, mime == null ? "*/*" : mime);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            context.startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(context, context.getString(R.string.toast_no_app), Toast.LENGTH_SHORT).show();
        }
    }

    // 本地保存位置：Android 10 及以上写入系统下载目录，其余写入应用外部目录（无需存储权限）
    private LocalTarget createLocalTarget(String name) throws IOException {
        String externalRoot = Environment.getExternalStorageDirectory().getAbsolutePath();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            String relative = Environment.DIRECTORY_DOWNLOADS + "/Easycontrol";
            ContentValues values = new ContentValues();
            values.put(MediaStore.Downloads.DISPLAY_NAME, name);
            values.put(MediaStore.Downloads.RELATIVE_PATH, relative);
            Uri uri = context.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new IOException("insert fail");
            OutputStream stream = context.getContentResolver().openOutputStream(uri);
            if (stream == null) throw new IOException("open fail");
            return new LocalTarget(stream, externalRoot + "/" + relative + "/" + name, uri, "primary:" + relative);
        }
        File dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        if (dir == null) throw new IOException("no external dir");
        File file = new File(dir, name);
        // 避免覆盖已有文件
        int index = 1;
        while (file.exists()) {
            int dot = name.lastIndexOf('.');
            String newName = dot > 0 ? name.substring(0, dot) + "(" + index + ")" + name.substring(dot) : name + "(" + index + ")";
            file = new File(dir, newName);
            index++;
        }
        String folderRelative = dir.getAbsolutePath().replace(externalRoot + "/", "");
        return new LocalTarget(new FileOutputStream(file), file.getAbsolutePath(), null, "primary:" + folderRelative);
    }

    private static class LocalTarget {
        final OutputStream stream;
        final String path;
        final Uri uri;
        final String folderDocumentId;

        LocalTarget(OutputStream stream, String path, Uri uri, String folderDocumentId) {
            this.stream = stream;
            this.path = path;
            this.uri = uri;
            this.folderDocumentId = folderDocumentId;
        }
    }

    private void queryDevices() {
        ArrayList<Device> rawDevices = AppData.dbHelper.getAll();
        ArrayList<Device> tmp1 = new ArrayList<>();
        ArrayList<Device> tmp2 = new ArrayList<>();
        for (Device device : rawDevices) {
            if (device.isLinkDevice() && AdbTools.usbDevicesList.containsKey(device.address))
                tmp1.add(device);
            else if (device.isNetworkDevice()) tmp2.add(device);
        }
        AdbTools.devicesList.clear();
        AdbTools.devicesList.addAll(tmp1);
        AdbTools.devicesList.addAll(tmp2);
    }

    private void restartWireless(Device device) {
        Pair<ItemLoadingBinding, Dialog> loading = ViewTools.createLoading(context);
        loading.second.show();
        AdbTools.restartOnTcpip(device, result -> AppData.uiHandler.post(() -> {
            ViewTools.dismiss(loading.second);
            Toast.makeText(context, context.getString(result ? R.string.toast_success : R.string.toast_fail), Toast.LENGTH_SHORT).show();
        }));
    }

    private void reset(Device device) {
        Pair<ItemLoadingBinding, Dialog> loading = ViewTools.createLoading(context);
        loading.second.show();
        AdbTools.runOnceCmd(device, "wm size reset; wm density reset", result -> AppData.uiHandler.post(() -> {
            ViewTools.dismiss(loading.second);
            Toast.makeText(context, context.getString(result ? R.string.toast_success : R.string.toast_fail), Toast.LENGTH_SHORT).show();
        }));
    }

    public void pushFile(InputStream inputStream, String fileName) {
        if (inputStream == null) return;
        Pair<ItemLoadingBinding, Dialog> loading = ViewTools.createLoading(context);
        loading.second.show();
        // 被控机上的最终保存路径（文件名含中文等字符时会被替换成随机名）
        final String[] remotePath = new String[1];
        AdbTools.pushFile(sendFileDevice, inputStream, fileName, process -> AppData.uiHandler.post(() -> {
            if (process < 0) {
                ViewTools.dismiss(loading.second);
                Toast.makeText(context, context.getString(R.string.toast_fail), Toast.LENGTH_SHORT).show();
            } else if (process == 100) {
                ViewTools.dismiss(loading.second);
                // 路径较长，用弹窗提示避免 Toast 截断
                new AlertDialog.Builder(context)
                        .setTitle(context.getString(R.string.dialog_push_success_title))
                        .setMessage(context.getString(R.string.dialog_push_success_message, remotePath[0] == null ? "" : remotePath[0]))
                        .setPositiveButton(android.R.string.ok, null)
                        .show();
            } else loading.first.text.setText(process + " %");
        }), path -> remotePath[0] = path);
    }

    public void update() {
        queryDevices();
        notifyDataSetChanged();
    }

}
