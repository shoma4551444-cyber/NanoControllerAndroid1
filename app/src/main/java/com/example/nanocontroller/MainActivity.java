package com.example.nanocontroller;

import android.app.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.hardware.usb.UsbManager;
import com.hoho.android.usbserial.driver.*;
import com.hoho.android.usbserial.util.SerialInputOutputManager;
import java.util.*;

public class MainActivity extends Activity {
    private UsbSerialPort port;
    private TextView status;
    private final Map<Integer,Switch> digital = new LinkedHashMap<>();
    private final int[] digitalPins = {2,4,7,8,12,13,14,15,16,17,18,19};
    private final int[] pwmPins = {3,5,6,9,10,11};

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout page = new LinearLayout(this); page.setOrientation(1); page.setPadding(16,16,16,16);
        Button connect = new Button(this); connect.setText("Подключить Arduino по USB"); page.addView(connect);
        status = new TextView(this); status.setText("Не подключено"); page.addView(status);
        connect.setOnClickListener(v -> connectUsb());
        ScrollView scroll = new ScrollView(this); LinearLayout controls = new LinearLayout(this); controls.setOrientation(1);
        for (int p : digitalPins) {
            Switch s = new Switch(this); s.setText(p >= 14 ? "A"+(p-14) : "D"+p); s.setPadding(4,8,4,8);
            s.setOnCheckedChangeListener((button, checked) -> send("D,"+p+","+(checked?1:0)));
            digital.put(p,s); controls.addView(s);
        }
        TextView hint = new TextView(this); hint.setText("\nPWM выходы (частота/скважность):"); controls.addView(hint);
        for (int p : pwmPins) {
            TextView label = new TextView(this); label.setText("D"+p+" — скважность %"); controls.addView(label);
            SeekBar bar = new SeekBar(this); bar.setMax(100); controls.addView(bar);
            final int pin=p; bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onProgressChanged(SeekBar b,int value,boolean user){ if(user) label.setText("D"+pin+" — скважность "+value+"%"); }
                public void onStartTrackingTouch(SeekBar b){}
                public void onStopTrackingTouch(SeekBar b){ send("P,"+pin+",1000,"+b.getProgress()); }
            });
        }
        scroll.addView(controls); page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1)); setContentView(page);
    }

    private void connectUsb() {
        try {
            UsbManager manager=(UsbManager)getSystemService(USB_SERVICE);
            List<UsbSerialDriver> drivers=UsbSerialProber.getDefaultProber().findAllDrivers(manager);
            if(drivers.isEmpty()){ status.setText("USB-устройство не найдено. Проверь OTG и кабель."); return; }
            UsbSerialDriver driver=drivers.get(0);
            if(!manager.hasPermission(driver.getDevice())) {
                PendingIntent pi=PendingIntent.getBroadcast(this,0,new android.content.Intent("com.example.nanocontroller.USB_PERMISSION"),PendingIntent.FLAG_IMMUTABLE);
                manager.requestPermission(driver.getDevice(),pi);
                status.setText("Запрошено разрешение USB. Нажми подключить ещё раз после разрешения."); return;
            }
            port=driver.getPorts().get(0); port.open(manager.openDevice(driver.getDevice())); port.setParameters(115200,8,UsbSerialPort.STOPBITS_1,UsbSerialPort.PARITY_NONE);
            status.setText("Arduino подключена. Ожидание состояния…");
            new SerialInputOutputManager(port, new SerialInputOutputManager.Listener(){
                public void onNewData(byte[] data){ final String s=new String(data); runOnUiThread(()->status.setText("USB: "+s.trim())); }
                public void onRunError(Exception e){ runOnUiThread(()->status.setText("Ошибка USB: "+e.getMessage())); }
            }).start();
            send("GET");
        } catch(Exception e){ status.setText("Ошибка подключения: "+e.getMessage()); }
    }
    private void send(String line) {
        try { if(port==null){status.setText("Сначала подключи Arduino");return;} port.write((line+"\n").getBytes(),1000); }
        catch(Exception e){ status.setText("Ошибка отправки: "+e.getMessage()); }
    }
}
