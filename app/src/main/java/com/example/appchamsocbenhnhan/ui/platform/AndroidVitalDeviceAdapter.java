package com.example.appchamsocbenhnhan.ui.platform;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.content.ContextCompat;

import com.example.appchamsocbenhnhan.core.platform.BloodPressureParser;
import com.example.appchamsocbenhnhan.core.platform.VitalDevicePort;
import com.example.appchamsocbenhnhan.data.model.VitalMeasurement;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class AndroidVitalDeviceAdapter implements VitalDevicePort {

    private static final UUID CCCD =
            UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");

    private static final long TIMEOUT_MS = 20000;

    private final Context context;
    private BluetoothGatt gatt;

    public AndroidVitalDeviceAdapter(Context context) {
        this.context = context.getApplicationContext();
    }

    @Override
    public boolean isReady() {
        BluetoothManager bm =
                (BluetoothManager) context.getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothAdapter adapter = bm == null ? null : bm.getAdapter();
        return adapter != null && adapter.isEnabled() && hasPermission();
    }

    public boolean hasHardware() {
        BluetoothManager bm =
                (BluetoothManager) context.getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothAdapter adapter = bm == null ? null : bm.getAdapter();
        return adapter != null && adapter.isEnabled();
    }

    private boolean hasPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH)
                == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void read(Listener listener) {
        if (!isReady()) {
            listener.onError("Bluetooth chưa bật hoặc chưa được cấp quyền. "
                    + "Bạn vẫn nhập tay số đo được như bình thường.");
            return;
        }
        BluetoothManager bm =
                (BluetoothManager) context.getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothDevice device = firstPairedMonitor(bm.getAdapter());
        if (device == null) {
            listener.onError("Chưa ghép đôi máy đo nào với điện thoại. "
                    + "Hãy ghép đôi trong phần cài đặt Bluetooth trước.");
            return;
        }
        connectAndRead(device, listener);
    }

    @SuppressLint("MissingPermission")
    private BluetoothDevice firstPairedMonitor(BluetoothAdapter adapter) {
        try {
            for (BluetoothDevice d : adapter.getBondedDevices()) {
                return d;
            }
        } catch (SecurityException ignored) {

        }
        return null;
    }

    @SuppressLint("MissingPermission")
    private void connectAndRead(BluetoothDevice device, Listener listener) {
        final List<VitalMeasurement> collected = new ArrayList<>();
        final boolean[] done = {false};
        final String name = safeName(device);
        final String address = safeAddress(device);

        try {
            gatt = device.connectGatt(context, false, new BluetoothGattCallback() {
                @Override
                public void onConnectionStateChange(BluetoothGatt g, int status, int newState) {
                    if (newState == BluetoothGatt.STATE_CONNECTED) {
                        g.discoverServices();
                    } else if (newState == BluetoothGatt.STATE_DISCONNECTED && !done[0]) {
                        done[0] = true;
                        finish(collected, listener);
                    }
                }

                @Override
                public void onServicesDiscovered(BluetoothGatt g, int status) {
                    BluetoothGattService svc =
                            g.getService(UUID.fromString(BloodPressureParser.SERVICE_UUID));
                    if (svc == null) {
                        done[0] = true;
                        listener.onError("Máy “" + name + "” không phải máy đo huyết áp "
                                + "theo chuẩn, hoặc chưa bật.");
                        close();
                        return;
                    }
                    BluetoothGattCharacteristic ch = svc.getCharacteristic(
                            UUID.fromString(BloodPressureParser.MEASUREMENT_UUID));
                    if (ch == null) {
                        done[0] = true;
                        listener.onError("Máy đo không cung cấp số đo theo chuẩn.");
                        close();
                        return;
                    }
                    g.setCharacteristicNotification(ch, true);

                    BluetoothGattDescriptor d = ch.getDescriptor(CCCD);
                    if (d != null) {
                        d.setValue(BluetoothGattDescriptor.ENABLE_INDICATION_VALUE);
                        g.writeDescriptor(d);
                    }
                }

                @Override
                public void onCharacteristicChanged(BluetoothGatt g,
                                                    BluetoothGattCharacteristic ch) {
                    VitalMeasurement m =
                            BloodPressureParser.parse(ch.getValue(), name, address);
                    if (m != null) {
                        collected.add(m);
                    }
                }
            });
        } catch (SecurityException e) {
            listener.onError("Ứng dụng chưa được cấp quyền kết nối Bluetooth.");
            return;
        }

        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            if (!done[0]) {
                done[0] = true;
                finish(collected, listener);
            }
        }, TIMEOUT_MS);
    }

    private void finish(List<VitalMeasurement> collected, Listener listener) {
        close();
        if (collected.isEmpty()) {
            listener.onError("Không đọc được số đo nào từ máy. "
                    + "Hãy đo lại rồi thử, hoặc nhập tay.");
        } else {
            listener.onReadings(collected);
        }
    }

    @SuppressLint("MissingPermission")
    public void close() {
        if (gatt != null) {
            try {
                gatt.close();
            } catch (SecurityException ignored) {

            }
            gatt = null;
        }
    }

    @SuppressLint("MissingPermission")
    private static String safeName(BluetoothDevice d) {
        try {
            String n = d.getName();
            return n == null || n.trim().isEmpty() ? "Máy đo không rõ tên" : n;
        } catch (SecurityException e) {
            return "Máy đo không rõ tên";
        }
    }

    private static String safeAddress(BluetoothDevice d) {
        try {
            return d.getAddress();
        } catch (SecurityException e) {
            return null;
        }
    }
}
