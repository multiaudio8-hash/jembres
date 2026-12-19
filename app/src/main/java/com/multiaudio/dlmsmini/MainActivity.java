package com.multiaudio.dlmsmini;

import android.Manifest;
import android.app.*;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class MainActivity extends Activity {
  static final UUID SERVICE=UUID.fromString("6E400001-B5A3-F393-E0A9-E50E24DCCA9E");
  static final UUID RX=UUID.fromString("6E400002-B5A3-F393-E0A9-E50E24DCCA9E");
  static final UUID TX=UUID.fromString("6E400003-B5A3-F393-E0A9-E50E24DCCA9E");
  static final UUID CCCD=UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
  BluetoothAdapter adapter; BluetoothGatt gatt; BluetoothGattCharacteristic txChar,rxChar;
  BluetoothLeScanner bleScanner; ScanCallback activeScan; final Handler scanHandler=new Handler(Looper.getMainLooper()); boolean scanning=false;
  TextView status; LinearLayout body, tabs; JSONObject state=new JSONObject();
  ByteArrayOutputStreamEx stateBuf=new ByteArrayOutputStreamEx(); int stateTotal=-1;
  final int bg=Color.rgb(8,10,14), panel=Color.rgb(22,25,32), gold=Color.rgb(255,174,40), white=Color.WHITE;
  String current="HOME";

  @Override public void onCreate(Bundle b){super.onCreate(b); getWindow().setStatusBarColor(bg); getWindow().setNavigationBarColor(bg);
    BluetoothManager bm=(BluetoothManager)getSystemService(BLUETOOTH_SERVICE); adapter=bm.getAdapter(); buildShell(); requestBlePermissions();
  }
  void buildShell(){
    LinearLayout root=new LinearLayout(this); root.setOrientation(1); root.setPadding(14,12,14,10); root.setBackgroundColor(bg); setContentView(root);
    TextView brand=new TextView(this); brand.setText("MULTI AUDIO  •  DIGITAL SOUND PROCESSOR"); brand.setTextColor(gold); brand.setTextSize(18); brand.setGravity(17); brand.setPadding(4,12,4,12); root.addView(brand);
    status=new TextView(this); status.setText("BLE: belum terhubung"); status.setTextColor(white); status.setGravity(17); root.addView(status);
    Button scan=button("CARI DLMS MINI"); scan.setOnClickListener(v->scan()); root.addView(scan);
    ScrollView scroll=new ScrollView(this); body=new LinearLayout(this); body.setOrientation(1); scroll.addView(body); root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    tabs=new LinearLayout(this); tabs.setOrientation(1); String[][] rows={{"HOME","ROUTE","GAIN"},{"EQ","CROSSOVER","DELAY"},{"GATE","LIMIT","PRESET"}};
    for(String[] row:rows){LinearLayout r=new LinearLayout(this); for(String s:row){Button x=button(s); x.setTextSize(11); r.addView(x,new LinearLayout.LayoutParams(0,48,1)); x.setOnClickListener(v->show(s));} tabs.addView(r);}
    root.addView(tabs); show("HOME");
  }
  Button button(String s){Button b=new Button(this); b.setText(s); b.setTextColor(gold); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(panel)); return b;}
  TextView label(String s){TextView t=new TextView(this);t.setText(s);t.setTextColor(white);t.setTextSize(15);t.setPadding(8,12,8,6);return t;}
  void requestBlePermissions(){
    if(Build.VERSION.SDK_INT>=31){ArrayList<String> p=new ArrayList<>(); if(checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)!=PackageManager.PERMISSION_GRANTED)p.add(Manifest.permission.BLUETOOTH_SCAN); if(checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED)p.add(Manifest.permission.BLUETOOTH_CONNECT); if(!p.isEmpty())requestPermissions(p.toArray(new String[0]),7);}
    else if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED) requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION},7);
  }
  void scan(){
    if(adapter==null){status.setText("Bluetooth tidak tersedia pada HP ini");return;}
    try{
      if(!adapter.isEnabled()){status.setText("Aktifkan Bluetooth HP");return;}
      if(Build.VERSION.SDK_INT>=31 && (checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)!=PackageManager.PERMISSION_GRANTED || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED)){
        status.setText("Izinkan Nearby devices, lalu tekan CARI DLMS MINI lagi");requestBlePermissions();return;
      }
      bleScanner=adapter.getBluetoothLeScanner();
      if(bleScanner==null){status.setText("BLE scanner tidak tersedia. Matikan/aktifkan Bluetooth HP");return;}
      if(scanning && activeScan!=null){try{bleScanner.stopScan(activeScan);}catch(Exception ignored){}}
      scanning=true; status.setText("Memindai BLE... dekatkan HP ke ESP32");
      activeScan=new ScanCallback(){
        @Override public void onScanResult(int type,ScanResult result){
          BluetoothDevice d=result.getDevice(); String name=null; boolean serviceMatch=false;
          try{if(d!=null)name=d.getName();}catch(SecurityException ignored){}
          ScanRecord rec=result.getScanRecord();
          if(rec!=null){if(rec.getDeviceName()!=null)name=rec.getDeviceName();
            List<ParcelUuid> uuids=rec.getServiceUuids();
            if(uuids!=null)for(ParcelUuid u:uuids)if(SERVICE.equals(u.getUuid()))serviceMatch=true;
          }
          boolean nameMatch=name!=null && (name.equalsIgnoreCase("DLMS MINI") || name.toUpperCase(Locale.ROOT).contains("DLMS"));
          if(serviceMatch || nameMatch){
            stopBleScan(); final BluetoothDevice found=d; final String foundName=name==null?"ESP32 DLMS":name;
            runOnUiThread(()->{status.setText("ESP32 ditemukan: "+foundName+" • menghubungkan...");connect(found);});
          }
        }
        @Override public void onScanFailed(int error){stopBleScan();runOnUiThread(()->status.setText("Scan BLE gagal (kode "+error+"). Periksa izin dan Bluetooth HP."));}
      };
      bleScanner.startScan(activeScan);
      scanHandler.postDelayed(()->{if(scanning){stopBleScan();status.setText("ESP32 belum ditemukan. Pastikan firmware BLE aktif dan dekatkan HP.");}},15000);
    }catch(SecurityException e){stopBleScan();status.setText("Izin Nearby devices / Bluetooth belum diberikan");}
     catch(Exception e){stopBleScan();status.setText("Tidak dapat memulai scan BLE: "+e.getMessage());}
  }
  void stopBleScan(){if(scanning && bleScanner!=null && activeScan!=null){try{bleScanner.stopScan(activeScan);}catch(Exception ignored){}}scanning=false;activeScan=null;}
  void connect(BluetoothDevice d){if(d==null){status.setText("Perangkat BLE tidak valid");return;}stopBleScan();status.setText("Menghubungkan ke ESP32...");try{gatt=d.connectGatt(this,false,callback);}catch(SecurityException e){status.setText("Izin koneksi ditolak");}}
  final BluetoothGattCallback callback=new BluetoothGattCallback(){
    @Override public void onConnectionStateChange(BluetoothGatt g,int st,int ns){runOnUiThread(()->status.setText(ns==BluetoothProfile.STATE_CONNECTED?"BLE tersambung • mencari layanan":"BLE terputus"));if(ns==BluetoothProfile.STATE_CONNECTED){try{g.requestMtu(247);g.discoverServices();}catch(Exception e){}}}
    @Override public void onMtuChanged(BluetoothGatt g,int mtu,int st){g.discoverServices();}
    @Override public void onServicesDiscovered(BluetoothGatt g,int st){BluetoothGattService s=g.getService(SERVICE);if(s==null){runOnUiThread(()->status.setText("Service DLMS tidak ditemukan"));return;}rxChar=s.getCharacteristic(RX);txChar=s.getCharacteristic(TX);try{g.setCharacteristicNotification(txChar,true);BluetoothGattDescriptor d=txChar.getDescriptor(CCCD);if(d!=null){d.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);g.writeDescriptor(d);}}catch(Exception e){} send("STATE");}
    @Override public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c){receive(c.getValue());}
    @Override public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c,byte[] value){receive(value);}
    @Override public void onCharacteristicWrite(BluetoothGatt g,BluetoothGattCharacteristic c,int st){}
  };
  void receive(byte[] b){if(b==null||b.length==0)return;int type=b[0]&255;
    if(type==0x52){String s=new String(b,1,b.length-1,StandardCharsets.UTF_8);runOnUiThread(()->status.setText("BLE tersambung • "+s));}
    else if(type==0x53&&b.length>=5){int seq=((b[1]&255)<<8)|(b[2]&255),total=((b[3]&255)<<8)|(b[4]&255);synchronized(stateBuf){if(seq==0){stateBuf.reset();stateTotal=total;}if(total!=stateTotal)return;stateBuf.write(b,5,b.length-5);if(seq==total-1){try{state=new JSONObject(stateBuf.toStringUtf8());runOnUiThread(()->show(current));}catch(Exception e){runOnUiThread(()->status.setText("Format STATE tidak valid"));}}}}
  }
  void send(String s){if(gatt==null||rxChar==null){status.setText("Hubungkan DLMS MINI dahulu");return;}try{rxChar.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);rxChar.setValue(s.getBytes(StandardCharsets.UTF_8));gatt.writeCharacteristic(rxChar);}catch(Exception e){status.setText("Gagal mengirim perintah BLE");}}
  void set(String key,String value){send("SET|"+key+"|"+value);}
  void show(String page){current=page;body.removeAllViews();body.addView(label(page+"  /  DLMS MINI"));
    if(gatt==null){body.addView(label("Hubungkan perangkat melalui tombol CARI DLMS MINI."));return;}
    try{
      if(page.equals("HOME")){body.addView(label("Status koneksi: aktif"));body.addView(label("Sample rate: 48 kHz"));body.addView(label("Input A/B dan Output 1–4 tersedia melalui menu."));send("STATE");}
      else if(page.equals("ROUTE")){for(int in=0;in<2;in++)for(int o=0;o<4;o++){final int a=in, z=o;CheckBox c=new CheckBox(this);c.setText("INPUT "+(in==0?"A":"B")+"  →  OUTPUT "+(o+1));c.setTextColor(white);int mask=state.optInt(in==0?"routeA":"routeB",0);c.setChecked((mask&(1<<o))!=0);c.setOnCheckedChangeListener((v,on)->set("route",a+","+z+","+(on?1:0)));body.addView(c);}}
      else if(page.equals("GAIN")){for(int in=0;in<2;in++){final int ch=in;body.addView(label("INPUT "+(in==0?"A":"B")));int val=arr(state,"inputGain",in,67);addSeek("Gain",val,0,100,n->set("igain",ch+","+n));addToggle("Mute",arr(state,"inputMute",in,0)==1,on->set("imute",ch+","+(on?1:0)));addToggle("Invert",arr(state,"inputInvert",in,0)==1,on->set("iinvert",ch+","+(on?1:0)));}for(int o=0;o<4;o++){final int ch=o;body.addView(label("OUTPUT "+(o+1)));JSONArray a=state.optJSONArray("output");for(int k=5;k<=7;k++){final int ix=k;int v= a!=null&&a.optJSONArray(o)!=null?a.optJSONArray(o).optInt(k,50):50;if(k==5)addSeek("Gain",v,0,100,n->set("oparam",ch+",5,"+n));else addToggle(k==6?"Mute":"Invert",v==1,on->set("oparam",ch+","+ix+","+(on?1:0)));}}}
      else if(page.equals("EQ")){for(int ch=0;ch<6;ch++){final int c=ch;body.addView(label(ch<2?"INPUT "+(ch==0?"A":"B"):"OUTPUT "+(ch-1)));for(int band=0;band<10;band++){final int b=band;int val=arr2(state,"eqGain",ch,band,0);addSeek(new String[]{"31","63","125","250","500","1k","2k","4k","8k","16k"}[band]+" Hz",val+12,0,24,n->set("eq",c+","+b+","+(n-12)));}}}
      else if(page.equals("CROSSOVER")){for(int o=0;o<4;o++){final int ch=o;JSONArray a=state.optJSONArray("cross");JSONArray x=a==null?null:a.optJSONArray(o);body.addView(label("OUTPUT "+(o+1)));addToggle("HPF ON",x!=null&&x.optInt(0)==1,on->crossSet(ch,x,on,0));addSeek("HPF Hz",x==null?10:x.optInt(1,10),5,20000,n->crossValue(ch,x,1,n));addSeek("HPF slope",x==null?1:x.optInt(2,1),0,2,n->crossValue(ch,x,2,n));addSeek("HPF type LR/Butter/Bessel",x==null?0:x.optInt(3,0),0,2,n->crossValue(ch,x,3,n));addToggle("LPF ON",x!=null&&x.optInt(4)==1,on->crossSet(ch,x,on,4));addSeek("LPF Hz",x==null?3000:x.optInt(5,3000),5,20000,n->crossValue(ch,x,5,n));addSeek("LPF slope",x==null?1:x.optInt(6,1),0,2,n->crossValue(ch,x,6,n));addSeek("LPF type LR/Butter/Bessel",x==null?0:x.optInt(7,0),0,2,n->crossValue(ch,x,7,n));}}
      else if(page.equals("DELAY")){for(int o=0;o<4;o++){final int ch=o;body.addView(label("OUTPUT "+(o+1)));addSeek("Delay ms",arr(state,"delay",o,0),0,300,n->set("delay",ch+","+n));}}
      else if(page.equals("GATE")||page.equals("LIMIT")){int ty=page.equals("GATE")?0:1;JSONArray effects=state.optJSONArray("effects");for(int ch=0;ch<6;ch++){final int c=ch,t=ty;body.addView(label(ch<2?"INPUT "+(ch==0?"A":"B"):"OUTPUT "+(ch-1)));for(int p=0;p<4;p++){final int ix=p;int v=0;try{v=effects.getJSONArray(ch).getJSONArray(ty).optInt(p);}catch(Exception e){}int min=p==0?(ty==0?-60:-24):p==1?(ty==0?-80:1):p==2?1:10;int max=p==0?0:p==1?(ty==0?0:20):p==2?100:500;addSeek(new String[]{"Threshold","Range / Ratio","Attack ms","Release ms"}[p],v-min,0,max-min,n->set("effect",c+","+t+","+ix+","+(n+min)));}}}
      else if(page.equals("PRESET")){JSONArray p=state.optJSONArray("preset");for(int i=0;i<5;i++){final int n=i;boolean filled=p!=null&&p.optBoolean(i);body.addView(label("CUSTOM "+(i+1)+"  •  "+(filled?"TERISI":"KOSONG")));LinearLayout row=new LinearLayout(this);for(String act:new String[]{"load","save","delete"}){Button b=button(act.toUpperCase());row.addView(b,new LinearLayout.LayoutParams(0,48,1));b.setOnClickListener(v->send("PRESET|"+act+"|"+n));}body.addView(row);}}
    }catch(Exception e){body.addView(label("Data belum tersedia. Tarik ulang STATE."));}
  }
  interface IntChange{void on(int v);} interface BoolChange{void on(boolean v);}
  void addSeek(String title,int value,int min,int max,IntChange cb){body.addView(label(title+" : "+value));SeekBar s=new SeekBar(this);s.setMax(Math.max(1,max-min));s.setProgress(Math.max(0,Math.min(max-min,value-min)));body.addView(s);s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){int last=-999;public void onProgressChanged(SeekBar b,int p,boolean u){if(u){int n=p+min;if(n!=last){last=n;cb.on(n);}}}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});}
  void addToggle(String title,boolean value,BoolChange cb){Switch s=new Switch(this);s.setText(title);s.setTextColor(white);s.setChecked(value);s.setOnCheckedChangeListener((b,on)->cb.on(on));body.addView(s);}
  int arr(JSONObject j,String k,int i,int d){JSONArray a=j.optJSONArray(k);return a==null?d:a.optInt(i,d);}
  int arr2(JSONObject j,String k,int i,int b,int d){try{return j.getJSONArray(k).getJSONArray(i).optInt(b,d);}catch(Exception e){return d;}}
  void crossSet(int ch,JSONArray old,boolean on,int idx){int[] v=new int[8];for(int i=0;i<8;i++)v[i]=old==null?new int[]{0,10,1,0,0,3000,1,0}[i]:old.optInt(i);v[idx]=on?1:0;set("cross",ch+","+v[0]+","+v[1]+","+v[2]+","+v[3]+","+v[4]+","+v[5]+","+v[6]+","+v[7]);}
  void crossValue(int ch,JSONArray old,int idx,int n){int[] v=new int[8];for(int i=0;i<8;i++)v[i]=old==null?new int[]{0,10,1,0,0,3000,1,0}[i]:old.optInt(i);v[idx]=n;set("cross",ch+","+v[0]+","+v[1]+","+v[2]+","+v[3]+","+v[4]+","+v[5]+","+v[6]+","+v[7]);}
  @Override protected void onDestroy(){stopBleScan();if(gatt!=null){gatt.close();gatt=null;}super.onDestroy();}
  static class ByteArrayOutputStreamEx extends java.io.ByteArrayOutputStream{String toStringUtf8(){return new String(toByteArray(),StandardCharsets.UTF_8);}}
}
