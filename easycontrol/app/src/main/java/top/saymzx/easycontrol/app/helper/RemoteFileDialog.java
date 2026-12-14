package top.saymzx.easycontrol.app.helper;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import top.saymzx.easycontrol.app.R;
import top.saymzx.easycontrol.app.adb.Adb;
import top.saymzx.easycontrol.app.client.tools.AdbTools;
import top.saymzx.easycontrol.app.entity.AppData;
import top.saymzx.easycontrol.app.entity.Device;
import top.saymzx.easycontrol.app.entity.MyInterface;

// 接收文件时浏览被控机文件的弹窗：点目录进入，点文件即拉取到本机
public class RemoteFileDialog {

    // 行类型：目录 / 各类文件 / 提示文本(-1)
    private static final int TYPE_FOLDER = 0;
    private static final int TYPE_FILE = 1;
    private static final int TYPE_IMAGE = 2;
    private static final int TYPE_VIDEO = 3;
    private static final int TYPE_AUDIO = 4;
    private static final int TYPE_TEXT = 5;
    private static final int TYPE_DOC = 6;
    private static final int TYPE_ZIP = 7;
    private static final int TYPE_APK = 8;
    private static final int TYPE_TIP = -1;

    // 记住每个设备上次浏览到的目录
    private static final Map<String, String> lastPaths = new HashMap<>();

    private final Context context;
    private final Device device;
    private final MyInterface.MyFunctionString onPick;
    private AlertDialog dialog;
    private TextView pathView;
    private ListView listView;
    private ArrayAdapter<Row> adapter;
    private final List<Row> rows = new ArrayList<>();
    private String currentPath = "/sdcard";
    private boolean loading = false;

    public RemoteFileDialog(Context context, Device device, MyInterface.MyFunctionString onPick) {
        this.context = context;
        this.device = device;
        this.onPick = onPick;
        String last = lastPaths.get(device.uuid);
        if (last != null) currentPath = last;
    }

    public void show() {
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_remote_files, null);
        pathView = view.findViewById(R.id.remote_files_path);
        listView = view.findViewById(R.id.remote_files_list);
        adapter = new ArrayAdapter<Row>(context, R.layout.item_remote_file, rows) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View item = convertView != null ? convertView
                        : LayoutInflater.from(context).inflate(R.layout.item_remote_file, parent, false);
                ImageView icon = item.findViewById(R.id.remote_file_icon);
                TextView name = item.findViewById(R.id.remote_file_name);
                Row row = rows.get(position);
                name.setText(row.name);
                if (row.type == TYPE_TIP) {
                    icon.setVisibility(View.GONE);
                    name.setTextColor(context.getResources().getColor(R.color.onCardBackgroundSecond));
                } else {
                    icon.setVisibility(View.VISIBLE);
                    icon.setImageResource(iconOf(row.type));
                    icon.setImageTintList(ColorStateList.valueOf(context.getResources().getColor(colorOf(row.type))));
                    name.setTextColor(context.getResources().getColor(row.type == TYPE_FOLDER ? R.color.primary : R.color.onCardBackground));
                }
                return item;
            }
        };
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((parent, v, position, id) -> onItemClick(position));
        dialog = new AlertDialog.Builder(context)
                .setTitle(context.getString(R.string.dialog_pull_title))
                .setView(view)
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        // 返回键先回上一级，到根目录再关闭弹窗
        dialog.setOnKeyListener((d, keyCode, event) -> {
            if (keyCode == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_UP && !currentPath.equals("/")) {
                load(parentOf(currentPath));
                return true;
            }
            return false;
        });
        dialog.show();
        // 弹窗整体高度约为屏幕的 65%：先量出标题/按钮等占用，再把列表补到目标高度
        listView.post(() -> {
            float density = context.getResources().getDisplayMetrics().density;
            int screenHeight = context.getResources().getDisplayMetrics().heightPixels;
            int chrome = dialog.getWindow() != null && dialog.getWindow().getDecorView() != null
                    ? dialog.getWindow().getDecorView().getHeight() - listView.getHeight() : 0;
            if (chrome <= 0) chrome = (int) (190 * density);
            ViewGroup.LayoutParams lp = listView.getLayoutParams();
            lp.height = Math.max((int) (screenHeight * 0.68) - chrome, (int) (160 * density));
            listView.setLayoutParams(lp);
        });
        load(currentPath);
    }

    // 读取被控机目录并刷新列表
    private void load(String path) {
        currentPath = path;
        lastPaths.put(device.uuid, path);
        loading = true;
        pathView.setText(path);
        setRows(Collections.singletonList(new Row(context.getString(R.string.loading_text), null, TYPE_TIP)));
        new Thread(() -> {
            List<Row> tmp = new ArrayList<>();
            boolean failed = false;
            try {
                Adb adb = AdbTools.connectADB(device);
                // -1 强制每行一个条目：adb 的 shell 通道带伪终端，不加会按列输出
                String output = adb.runAdbCmd("ls -1 -a -p '" + path.replace("'", "'\\''") + "'");
                for (String line : output.split("\n")) {
                    // 伪终端下 ls 可能带颜色控制符，先去掉
                    String name = line.replaceAll("\u001B\\[[;\\d]*[ -/]*[@-~]", "").trim();
                    if (name.isEmpty()) continue;
                    // ls 的报错行（如无权限）直接视为读取失败
                    if (name.startsWith("ls:")) {
                        failed = true;
                        break;
                    }
                    boolean isDir = name.endsWith("/");
                    if (isDir) name = name.substring(0, name.length() - 1);
                    // 去掉目录后缀后再过滤 . 和 ..（ls -p 会把它们输出成 ./ 和 ../）
                    if (name.isEmpty() || name.equals(".") || name.equals("..")) continue;
                    tmp.add(new Row(isDir ? name + "/" : name, join(path, name), isDir ? TYPE_FOLDER : typeOf(name)));
                }
            } catch (Exception e) {
                failed = true;
            }
            // 目录在前，各自按名称排序
            tmp.sort((a, b) -> {
                boolean dirA = a.type == TYPE_FOLDER;
                boolean dirB = b.type == TYPE_FOLDER;
                if (dirA != dirB) return dirA ? -1 : 1;
                return a.name.compareToIgnoreCase(b.name);
            });
            List<Row> newRows = new ArrayList<>();
            // 「上一级」永远在首行：读取失败时也要能退回去
            if (!path.equals("/"))
                newRows.add(new Row(context.getString(R.string.dialog_files_parent), parentOf(path), TYPE_FOLDER));
            newRows.addAll(tmp);
            if (failed) newRows.add(new Row(context.getString(R.string.dialog_files_failed), null, TYPE_TIP));
            else if (tmp.isEmpty()) newRows.add(new Row(context.getString(R.string.dialog_files_empty), null, TYPE_TIP));
            AppData.uiHandler.post(() -> {
                setRows(newRows);
                loading = false;
            });
        }).start();
    }

    private void setRows(List<Row> newRows) {
        rows.clear();
        rows.addAll(newRows);
        adapter.notifyDataSetChanged();
    }

    private void onItemClick(int position) {
        if (loading) return;
        Row row = rows.get(position);
        if (row.path == null) return;
        if (row.type == TYPE_FOLDER) load(row.path);
        else {
            dialog.dismiss();
            onPick.run(row.path);
        }
    }

    // 按扩展名判断文件类型，用于显示图标与配色
    private static int typeOf(String name) {
        int dot = name.lastIndexOf('.');
        String ext = dot >= 0 ? name.substring(dot + 1).toLowerCase(Locale.US) : "";
        switch (ext) {
            case "jpg":
            case "jpeg":
            case "png":
            case "gif":
            case "bmp":
            case "webp":
            case "heic":
            case "heif":
                return TYPE_IMAGE;
            case "mp4":
            case "mkv":
            case "avi":
            case "mov":
            case "flv":
            case "wmv":
            case "3gp":
            case "webm":
                return TYPE_VIDEO;
            case "mp3":
            case "wav":
            case "flac":
            case "aac":
            case "ogg":
            case "m4a":
            case "amr":
                return TYPE_AUDIO;
            case "txt":
            case "log":
            case "json":
            case "xml":
            case "csv":
            case "md":
            case "ini":
            case "conf":
            case "yml":
            case "yaml":
                return TYPE_TEXT;
            case "pdf":
            case "doc":
            case "docx":
            case "xls":
            case "xlsx":
            case "ppt":
            case "pptx":
                return TYPE_DOC;
            case "zip":
            case "rar":
            case "7z":
            case "tar":
            case "gz":
            case "bz2":
            case "xz":
                return TYPE_ZIP;
            case "apk":
            case "xapk":
            case "apks":
                return TYPE_APK;
            default:
                return TYPE_FILE;
        }
    }

    private static int iconOf(int type) {
        switch (type) {
            case TYPE_FOLDER:
                return R.drawable.dir_floder;
            case TYPE_IMAGE:
                return R.drawable.ic_file_image;
            case TYPE_VIDEO:
                return R.drawable.ic_file_video;
            case TYPE_AUDIO:
                return R.drawable.ic_file_audio;
            case TYPE_TEXT:
                return R.drawable.ic_file_text;
            case TYPE_DOC:
                return R.drawable.ic_file;
            case TYPE_ZIP:
                return R.drawable.ic_file_zip;
            case TYPE_APK:
                return R.drawable.ic_file_apk;
            default:
                return R.drawable.ic_file;
        }
    }

    private static int colorOf(int type) {
        switch (type) {
            case TYPE_FOLDER:
                return R.color.primary;
            case TYPE_IMAGE:
                return R.color.fileImage;
            case TYPE_VIDEO:
                return R.color.fileVideo;
            case TYPE_AUDIO:
                return R.color.fileAudio;
            case TYPE_TEXT:
                return R.color.fileText;
            case TYPE_DOC:
                return R.color.fileDoc;
            case TYPE_ZIP:
                return R.color.fileZip;
            case TYPE_APK:
                return R.color.fileApk;
            default:
                return R.color.fileOther;
        }
    }

    private static String join(String dir, String name) {
        return dir.endsWith("/") ? dir + name : dir + "/" + name;
    }

    private static String parentOf(String path) {
        String tmp = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
        int index = tmp.lastIndexOf('/');
        return index <= 0 ? "/" : tmp.substring(0, index);
    }

    private static class Row {
        final String name;
        final String path;
        final int type;

        Row(String name, String path, int type) {
            this.name = name;
            this.path = path;
            this.type = type;
        }
    }
}
