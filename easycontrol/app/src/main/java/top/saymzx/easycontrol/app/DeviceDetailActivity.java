package top.saymzx.easycontrol.app;

import android.app.Dialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.util.Pair;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import top.saymzx.easycontrol.app.databinding.ActivityDeviceDetailBinding;
import top.saymzx.easycontrol.app.databinding.ItemLoadingBinding;
import top.saymzx.easycontrol.app.databinding.ItemScanAddressListBinding;
import top.saymzx.easycontrol.app.databinding.ItemSpinnerBinding;
import top.saymzx.easycontrol.app.databinding.ItemTextBinding;
import top.saymzx.easycontrol.app.entity.AppData;
import top.saymzx.easycontrol.app.entity.Device;
import top.saymzx.easycontrol.app.entity.MyInterface;
import top.saymzx.easycontrol.app.helper.MyBroadcastReceiver;
import top.saymzx.easycontrol.app.helper.PublicTools;
import top.saymzx.easycontrol.app.helper.ViewTools;

public class DeviceDetailActivity extends AppCompatActivity {
    private ActivityDeviceDetailBinding activityDeviceDetailBinding;
    private boolean isNew;
    private Device device;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ViewTools.setStatusAndNavBar(this);
        ViewTools.setLocale(this);
        activityDeviceDetailBinding = ActivityDeviceDetailBinding.inflate(this.getLayoutInflater());
        setContentView(activityDeviceDetailBinding.getRoot());
        // 获取Device
        String uuid = getIntent().getStringExtra("uuid");
        isNew = uuid == null;
        if (isNew) {
            device = new Device(UUID.randomUUID().toString(), Device.TYPE_NETWORK);
            device.name = AppData.dbHelper.getDefaultDeviceName();
        } else device = AppData.dbHelper.getByUUID(uuid);
        // 设备已被删除（UUID过期），直接退出
        if (device == null) {
            finish();
            return;
        }
        // 绘制UI
        drawUI();
        // 设置监听
        setListener();
    }

    // 绘制UI
    private static final String[] maxSizeList = new String[]{"2560", "1920", "1600", "1280", "1024", "800"};
    private static final String[] maxFpsList = new String[]{"90", "60", "40", "30", "20", "10"};
    private static final String[] maxVideoBitList = new String[]{"12", "8", "4", "2", "1"};
    // 自定义取值范围
    private static final int MAX_SIZE_MIN = 100, MAX_SIZE_MAX = 7680;
    private static final int MAX_FPS_MIN = 1, MAX_FPS_MAX = 240;
    private static final int MAX_VIDEO_BIT_MIN = 1, MAX_VIDEO_BIT_MAX = 100;
    // 自定义DPI范围
    private static final int DPI_MIN = 100, DPI_MAX = 800;

    // 整数值提供器（用于读取当前值）
    private interface IntProvider {
        int get();
    }

    private void drawUI() {
        // 预填写参数
        activityDeviceDetailBinding.name.setText(device.name);
        activityDeviceDetailBinding.address.setText(device.address);
        activityDeviceDetailBinding.startApp.setText(device.startApp);
        activityDeviceDetailBinding.adbPort.setText(String.valueOf(device.adbPort));
        activityDeviceDetailBinding.serverPort.setText(String.valueOf(device.serverPort));
        activityDeviceDetailBinding.customResolution.setVisibility(device.customResolutionOnConnect ? View.VISIBLE : View.GONE);
        activityDeviceDetailBinding.customResolutionWidth.setText(String.valueOf(device.customResolutionWidth));
        activityDeviceDetailBinding.customResolutionHeight.setText(String.valueOf(device.customResolutionHeight));
        // DPI 为 0 表示不修改，显示为空
        activityDeviceDetailBinding.customResolutionDpi.setText(device.customResolutionDpi > 0 ? String.valueOf(device.customResolutionDpi) : "");
        // 连接时操作
        activityDeviceDetailBinding.layoutOnConnect.setOnClickListener(v -> activityDeviceDetailBinding.layoutOnConnectSub.setVisibility(activityDeviceDetailBinding.layoutOnConnectSub.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        activityDeviceDetailBinding.layoutOnConnectSub.addView(ViewTools.createSwitchCard(this, getString(R.string.device_custom_resolution_on_connect), getString(R.string.device_custom_resolution_on_connect_detail), device.customResolutionOnConnect, isChecked -> activityDeviceDetailBinding.customResolution.setVisibility(isChecked ? View.VISIBLE : View.GONE)).getRoot(), 0);
        activityDeviceDetailBinding.layoutOnConnectSub.addView(ViewTools.createSwitchCard(this, getString(R.string.device_wake_on_connect), getString(R.string.device_wake_on_connect_detail), device.wakeOnConnect, isChecked -> device.wakeOnConnect = isChecked).getRoot());
        activityDeviceDetailBinding.layoutOnConnectSub.addView(ViewTools.createSwitchCard(this, getString(R.string.device_light_off_on_connect), getString(R.string.device_light_off_on_connect_detail), device.lightOffOnConnect, isChecked -> device.lightOffOnConnect = isChecked).getRoot());
        activityDeviceDetailBinding.layoutOnConnectSub.addView(ViewTools.createSwitchCard(this, getString(R.string.device_show_nav_bar_on_connect), getString(R.string.device_show_nav_bar_on_connect_detail), device.showNavBarOnConnect, isChecked -> device.showNavBarOnConnect = isChecked).getRoot());
        activityDeviceDetailBinding.layoutOnConnectSub.addView(ViewTools.createSwitchCard(this, getString(R.string.device_change_to_full_on_connect), getString(R.string.device_change_to_full_on_connect_detail), device.changeToFullOnConnect, isChecked -> device.changeToFullOnConnect = isChecked).getRoot());
        // 运行时操作
        activityDeviceDetailBinding.layoutOnRunning.setOnClickListener(v -> activityDeviceDetailBinding.layoutOnRunningSub.setVisibility(activityDeviceDetailBinding.layoutOnRunningSub.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        activityDeviceDetailBinding.layoutOnRunningSub.addView(ViewTools.createSwitchCard(this, getString(R.string.device_listen_clip_on_running), getString(R.string.device_listen_clip_on_running_detail), device.listenClip, isChecked -> device.listenClip = isChecked).getRoot());
        activityDeviceDetailBinding.layoutOnRunningSub.addView(ViewTools.createSwitchCard(this, getString(R.string.device_keep_wake_on_running), getString(R.string.device_keep_wake_on_running_detail), device.keepWakeOnRunning, isChecked -> device.keepWakeOnRunning = isChecked).getRoot());
        activityDeviceDetailBinding.layoutOnRunningSub.addView(ViewTools.createSwitchCard(this, getString(R.string.device_change_resolution_on_running), getString(R.string.device_change_resolution_on_running_detail), device.changeResolutionOnRunning, isChecked -> device.changeResolutionOnRunning = isChecked).getRoot());
        activityDeviceDetailBinding.layoutOnRunningSub.addView(ViewTools.createSwitchCard(this, getString(R.string.device_small_to_mini_on_running), getString(R.string.device_small_to_mini_on_running_detail), device.smallToMiniOnRunning, isChecked -> device.smallToMiniOnRunning = isChecked).getRoot());
        activityDeviceDetailBinding.layoutOnRunningSub.addView(ViewTools.createSwitchCard(this, getString(R.string.device_full_to_mini_on_running), getString(R.string.device_full_to_mini_on_running_detail), device.fullToMiniOnRunning, isChecked -> device.fullToMiniOnRunning = isChecked).getRoot());
        activityDeviceDetailBinding.layoutOnRunningSub.addView(ViewTools.createSwitchCard(this, getString(R.string.device_mini_timeout_on_running), getString(R.string.device_mini_timeout_on_running_detail), device.miniTimeoutOnRunning, isChecked -> device.miniTimeoutOnRunning = isChecked).getRoot());
        // 断开时操作
        activityDeviceDetailBinding.layoutOnClose.setOnClickListener(v -> activityDeviceDetailBinding.layoutOnCloseSub.setVisibility(activityDeviceDetailBinding.layoutOnCloseSub.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        activityDeviceDetailBinding.layoutOnCloseSub.addView(ViewTools.createSwitchCard(this, getString(R.string.device_lock_on_close), getString(R.string.device_lock_on_close_detail), device.lockOnClose, isChecked -> device.lockOnClose = isChecked).getRoot());
        activityDeviceDetailBinding.layoutOnCloseSub.addView(ViewTools.createSwitchCard(this, getString(R.string.device_light_on_close), getString(R.string.device_light_on_close_detail), device.lightOnClose, isChecked -> device.lightOnClose = isChecked).getRoot());
        activityDeviceDetailBinding.layoutOnCloseSub.addView(ViewTools.createSwitchCard(this, getString(R.string.device_mute_on_close), getString(R.string.device_mute_on_close_detail), device.muteOnClose, isChecked -> device.muteOnClose = isChecked).getRoot());
        activityDeviceDetailBinding.layoutOnCloseSub.addView(ViewTools.createSwitchCard(this, getString(R.string.device_reconnect_on_close), getString(R.string.device_reconnect_on_close_detail), device.reconnectOnClose, isChecked -> device.reconnectOnClose = isChecked).getRoot());
        // 参数
        activityDeviceDetailBinding.layoutOption.setOnClickListener(v -> activityDeviceDetailBinding.layoutOptionSub.setVisibility(activityDeviceDetailBinding.layoutOptionSub.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        activityDeviceDetailBinding.layoutOptionSub.addView(ViewTools.createSwitchCard(this, getString(R.string.device_is_audio), getString(R.string.device_is_audio_detail), device.isAudio, isChecked -> device.isAudio = isChecked).getRoot());
        addOptionSpinnerCard(getString(R.string.device_max_size), getString(R.string.device_max_size_detail), maxSizeList, device.maxSize, getString(R.string.dialog_custom_max_size), MAX_SIZE_MIN, MAX_SIZE_MAX, () -> device.maxSize, value -> device.maxSize = value);
        addOptionSpinnerCard(getString(R.string.device_max_fps), getString(R.string.device_max_fps_detail), maxFpsList, device.maxFps, getString(R.string.dialog_custom_max_fps), MAX_FPS_MIN, MAX_FPS_MAX, () -> device.maxFps, value -> device.maxFps = value);
        addOptionSpinnerCard(getString(R.string.device_max_video_bit), getString(R.string.device_max_video_bit_detail), maxVideoBitList, device.maxVideoBit, getString(R.string.dialog_custom_max_video_bit), MAX_VIDEO_BIT_MIN, MAX_VIDEO_BIT_MAX, () -> device.maxVideoBit, value -> device.maxVideoBit = value);
        activityDeviceDetailBinding.layoutOptionSub.addView(ViewTools.createSwitchCard(this, getString(R.string.device_use_h265), getString(R.string.device_use_h265_detail), device.useH265, isChecked -> device.useH265 = isChecked).getRoot());
        activityDeviceDetailBinding.layoutOptionSub.addView(ViewTools.createSwitchCard(this, getString(R.string.device_connect_on_start), getString(R.string.device_connect_on_start_detail), device.connectOnStart, isChecked -> device.connectOnStart = isChecked).getRoot());
    }

    // 创建带「自定义」选项的列表卡片
    private void addOptionSpinnerCard(String title, String detail, String[] presets, int current, String dialogTitle, int min, int max, IntProvider getter, MyInterface.MyFunctionInt setter) {
        String customLabel = getString(R.string.option_custom);
        List<String> items = new ArrayList<>(Arrays.asList(presets));
        String currentStr = String.valueOf(current);
        // 当前值不在预设中（即已是自定义值）时，插入到列表首位以便回显
        if (!items.contains(currentStr)) items.add(0, currentStr);
        items.add(customLabel);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(AppData.applicationContext, R.layout.item_spinner_item, items);
        ItemSpinnerBinding card = ItemSpinnerBinding.inflate(LayoutInflater.from(this));
        card.itemText.setText(title);
        card.itemDetail.setText(detail);
        card.itemSpinner.setAdapter(adapter);
        card.itemSpinner.setSelection(items.indexOf(currentStr));
        card.itemSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String selected = (String) parent.getItemAtPosition(position);
                if (customLabel.equals(selected)) {
                    // 选择「自定义」：弹出输入框
                    showCustomInputDialog(card.itemSpinner, adapter, items, presets, dialogTitle, getter.get(), min, max, setter);
                } else {
                    try {
                        setter.run(Integer.parseInt(selected));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        activityDeviceDetailBinding.layoutOptionSub.addView(card.getRoot());
    }

    // 自定义数值输入对话框
    private void showCustomInputDialog(Spinner spinner, ArrayAdapter<String> adapter, List<String> items, String[] presets, String title, int current, int min, int max, MyInterface.MyFunctionInt setter) {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(current));
        input.setSelection(input.getText().length());
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(input)
                .setPositiveButton(android.R.string.ok, null)
                .setNegativeButton(android.R.string.cancel, (d, w) ->
                        // 取消时回到当前值对应的选项
                        spinner.setSelection(items.indexOf(String.valueOf(current))))
                .create();
        dialog.setOnShowListener(l -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String s = input.getText().toString().trim();
            int value;
            try {
                value = Integer.parseInt(s);
                if (value < min || value > max) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                Toast.makeText(this, getString(R.string.toast_invalid_number, min, max), Toast.LENGTH_SHORT).show();
                return;
            }
            setter.run(value);
            // 刷新选项列表：自定义值替换旧值并回显
            items.clear();
            items.addAll(Arrays.asList(presets));
            String valueStr = String.valueOf(value);
            if (!items.contains(valueStr)) items.add(0, valueStr);
            items.add(getString(R.string.option_custom));
            adapter.notifyDataSetChanged();
            spinner.setSelection(items.indexOf(valueStr));
            dialog.dismiss();
        }));
        dialog.show();
    }

    // 设置监听
    private void setListener() {
        activityDeviceDetailBinding.backButton.setOnClickListener(v -> finish());
        activityDeviceDetailBinding.buttonScan.setOnClickListener(v -> scanAddress());
        // 设置确认按钮监听
        activityDeviceDetailBinding.ok.setOnClickListener(v -> {
            String name = String.valueOf(activityDeviceDetailBinding.name.getText());
            String address = String.valueOf(activityDeviceDetailBinding.address.getText());
            if (name.equals("----") || name.equals("") || address.equals("")) {
                Toast.makeText(this, getString(R.string.toast_config), Toast.LENGTH_SHORT).show();
                return;
            }
            device.name = name;
            device.address = device.isLinkDevice() ? device.uuid : address;
            device.startApp = String.valueOf(activityDeviceDetailBinding.startApp.getText());
            // 端口解析保护
            try {
                device.adbPort = Integer.parseInt(String.valueOf(activityDeviceDetailBinding.adbPort.getText()).trim());
                device.serverPort = Integer.parseInt(String.valueOf(activityDeviceDetailBinding.serverPort.getText()).trim());
            } catch (NumberFormatException e) {
                Toast.makeText(this, getString(R.string.toast_config), Toast.LENGTH_SHORT).show();
                return;
            }
            // 自定义分辨率
            String width = String.valueOf(activityDeviceDetailBinding.customResolutionWidth.getText());
            String height = String.valueOf(activityDeviceDetailBinding.customResolutionHeight.getText());
            device.customResolutionOnConnect = false;
            if (activityDeviceDetailBinding.customResolution.getVisibility() != View.GONE && !width.equals("") && !height.equals("")) {
                try {
                    int w = Integer.parseInt(width.trim());
                    int h = Integer.parseInt(height.trim());
                    if (w >= 500 && h >= 500) {
                        device.customResolutionOnConnect = true;
                        device.customResolutionWidth = w;
                        device.customResolutionHeight = h;
                    }
                } catch (NumberFormatException e) {
                    Toast.makeText(this, getString(R.string.toast_config), Toast.LENGTH_SHORT).show();
                    return;
                }
            }
            // 自定义DPI（可选）：留空或0 = 不修改
            String dpiText = String.valueOf(activityDeviceDetailBinding.customResolutionDpi.getText()).trim();
            device.customResolutionDpi = 0;
            if (!dpiText.isEmpty()) {
                try {
                    int dpi = Integer.parseInt(dpiText);
                    if (dpi < DPI_MIN || dpi > DPI_MAX) throw new NumberFormatException();
                    device.customResolutionDpi = dpi;
                } catch (NumberFormatException e) {
                    Toast.makeText(this, getString(R.string.toast_invalid_number, DPI_MIN, DPI_MAX), Toast.LENGTH_SHORT).show();
                    return;
                }
            }
            // 更新数据库
            if (isNew) AppData.dbHelper.insert(device);
            else AppData.dbHelper.update(device);
            Intent intent = new Intent();
            intent.setAction(MyBroadcastReceiver.ACTION_UPDATE_DEVICE_LIST);
            intent.setPackage(getPackageName());
            sendBroadcast(intent);
            finish();
        });
    }

    // 扫描局域网地址
    private void scanAddress() {
        Pair<ItemLoadingBinding, Dialog> loading = ViewTools.createLoading(this);
        loading.second.show();
        new Thread(() -> {
            java.util.List<String> scannedAddresses = PublicTools.scanAddress();
            ViewTools.dismiss(loading.second);
            AppData.uiHandler.post(() -> {
                // 扫描期间 Activity 可能已销毁（旋转/退出），此时 show 会抛 BadTokenException
                if (isFinishing() || isDestroyed()) return;
                ItemScanAddressListBinding scanAddressListView = ItemScanAddressListBinding.inflate(LayoutInflater.from(this));
                Dialog dialog = ViewTools.createDialog(this, true, scanAddressListView.getRoot());
                for (String i : scannedAddresses) {
                    ItemTextBinding text = ViewTools.createTextCard(this, i, () -> {
                        // 只填入纯IP地址，去掉可能的"(本机)"后缀
                        activityDeviceDetailBinding.address.setText(i.split(" \\(")[0]);
                        dialog.cancel();
                    });
                    scanAddressListView.list.addView(text.getRoot());
                }
                dialog.show();
            });
        }).start();
    }
}