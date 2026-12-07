package com.smartwificonnect.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.location.LocationManager;
import android.net.*;
import android.net.wifi.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private WifiManager wifi;
    private ConnectivityManager connectivity;
    private LinearLayout list;
    private TextView status, info;
    private Button portal;
    private boolean registered;
    private final int INK=Color.rgb(20,49,49), TEAL=Color.rgb(8,127,114), GRAY=Color.rgb(85,105,105);
    private final BroadcastReceiver receiver=new BroadcastReceiver(){
        @Override public void onReceive(Context c, Intent i){ showNetworks(); updateStatus(); }
    };
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable tick=new Runnable(){ public void run(){ updateStatus(); handler.postDelayed(this,2500); } };
    private int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private TextView text(String s,int size,int color,boolean bold){
        TextView v=new TextView(this); v.setText(s); v.setTextSize(size); v.setTextColor(color);
        if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD); return v;
    }
    private GradientDrawable bg(int c,int r){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));return d;}
    private Button button(String s,Runnable action){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setOnClickListener(v->action.run());return b;}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        wifi=(WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);
        connectivity=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(dp(18),dp(18),dp(18),dp(12));root.setBackgroundColor(Color.rgb(244,248,247));
        root.addView(text("Smart WiFi Connect",25,INK,true));
        root.addView(text("الشبكات القريبة • اتصال وفحص الإنترنت",15,GRAY,false));
        status=text("جاري فحص الاتصال…",17,INK,true);status.setPadding(dp(14),dp(14),dp(14),dp(14));status.setBackground(bg(Color.WHITE,14));
        LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,-2);sp.topMargin=dp(16);sp.bottomMargin=dp(8);root.addView(status,sp);
        LinearLayout actions=new LinearLayout(this);actions.addView(button("تحديث الشبكات",this::scan),new LinearLayout.LayoutParams(0,-2,1));actions.addView(button("إعدادات Wi-Fi",this::wifiSettings),new LinearLayout.LayoutParams(0,-2,1));root.addView(actions);
        portal=button("إعدادات تسجيل دخول الهوت سبوت",this::openPortal);root.addView(portal);portal.setVisibility(View.GONE);
        info=text("اسمح بالوصول إلى الموقع لعرض الشبكات المحيطة.",14,GRAY,false);info.setPadding(0,dp(8),0,dp(8));root.addView(info);
        ScrollView scroll=new ScrollView(this);list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);scroll.addView(list);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        root.addView(text("الاتصال بالشبكة المفتوحة لا يلغي مصادقة الهوت سبوت.",13,GRAY,false));
        setContentView(root);scan();
    }
    @Override protected void onStart(){super.onStart();IntentFilter f=new IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION);if(Build.VERSION.SDK_INT>=33)registerReceiver(receiver,f,Context.RECEIVER_EXPORTED);else registerReceiver(receiver,f);registered=true;handler.post(tick);}
    @Override protected void onResume(){super.onResume();updateStatus();showNetworks();}
    @Override protected void onStop(){handler.removeCallbacks(tick);if(registered){unregisterReceiver(receiver);registered=false;}super.onStop();}
    private boolean fine(){return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;}
    private boolean locationOn(){LocationManager lm=(LocationManager)getSystemService(LOCATION_SERVICE);if(Build.VERSION.SDK_INT>=28)return lm.isLocationEnabled();return lm.isProviderEnabled(LocationManager.GPS_PROVIDER)||lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER);}
    private void scan(){
        if(!fine()){requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},1);return;}
        if(!wifi.isWifiEnabled()){info.setText("شغّل Wi-Fi ثم اضغط تحديث.");wifiSettings();return;}
        if(!locationOn()){info.setText("فعّل خدمة الموقع لتمكين البحث عن الشبكات.");startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));return;}
        try{boolean requested=wifi.startScan();showNetworks();if(!requested)info.append(" • قد تكون النتائج من آخر فحص بسبب قيود أندرويد.");}catch(SecurityException e){info.setText("لا يوجد إذن كافٍ للبحث.");}
    }
    @Override public void onRequestPermissionsResult(int request,String[] p,int[] r){super.onRequestPermissionsResult(request,p,r);if(request==1){if(fine())scan();else info.setText("يلزم إذن الموقع الدقيق للبحث؛ يمكنك استخدام إعدادات Wi-Fi بدلاً منه.");}}
    private boolean isOpen(ScanResult r){String c=r.capabilities==null?"":r.capabilities.toUpperCase(Locale.ROOT);return !(c.contains("WEP")||c.contains("WPA")||c.contains("PSK")||c.contains("SAE")||c.contains("EAP")||c.contains("OWE")||c.contains("WAPI")||c.contains("DPP")||c.contains("PRIVACY"));}
    private void showNetworks(){
        if(list==null||!fine()||!wifi.isWifiEnabled()||!locationOn())return;
        try{
            Map<String,ScanResult> best=new HashMap<>();
            for(ScanResult r:wifi.getScanResults())if(r.SSID!=null&&!r.SSID.isEmpty()){String key=r.SSID+"\n"+isOpen(r);if(!best.containsKey(key)||best.get(key).level<r.level)best.put(key,r);}
            ArrayList<ScanResult> rows=new ArrayList<>(best.values());rows.sort((a,b)->Integer.compare(b.level,a.level));list.removeAllViews();
            info.setText(rows.isEmpty()?"لم تظهر شبكات؛ اضغط تحديث بعد تشغيل Wi-Fi.":"الشبكات المتوفرة: "+rows.size());
            for(ScanResult r:rows){boolean open=isOpen(r);LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(14),dp(12),dp(14),dp(12));card.setBackground(bg(Color.WHITE,12));
                TextView name=text(r.SSID,18,INK,true);name.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);card.addView(name);
                int bars=WifiManager.calculateSignalLevel(r.level,5);card.addView(text((open?"مفتوحة (Wi-Fi)":"محمية أو تتطلب إعداداً")+"  •  "+bars+"/4  •  "+r.level+" dBm",14,open?TEAL:GRAY,false));
                card.setContentDescription(r.SSID+"، "+(open?"مفتوحة":"محمية"));card.setOnClickListener(v->connect(r));card.setFocusable(true);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(8);list.addView(card,lp);
            }
        }catch(SecurityException e){info.setText("تعذر الوصول إلى نتائج البحث.");}
    }
    private void wifiSettings(){startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS));}
    private void connect(ScanResult r){
        if(!isOpen(r)){new AlertDialog.Builder(this).setTitle(r.SSID).setMessage("هذه الشبكة تتطلب إعداداً أو بيانات اتصال صالحة. افتح إعدادات Wi-Fi.").setPositiveButton("الإعدادات",(d,w)->wifiSettings()).setNegativeButton("إلغاء",null).show();return;}
        if(Build.VERSION.SDK_INT>=30){
            try{ArrayList<WifiNetworkSuggestion> networks=new ArrayList<>();networks.add(new WifiNetworkSuggestion.Builder().setSsid(r.SSID).build());Intent i=new Intent(Settings.ACTION_WIFI_ADD_NETWORKS);i.putParcelableArrayListExtra(Settings.EXTRA_WIFI_NETWORK_LIST,networks);startActivityForResult(i,2);return;}catch(RuntimeException e){wifiSettings();return;}
        }
        if(Build.VERSION.SDK_INT<29){try{WifiConfiguration config=new WifiConfiguration();config.SSID="\""+r.SSID.replace("\\","\\\\").replace("\"","\\\"")+"\"";config.allowedKeyManagement.set(WifiConfiguration.KeyMgmt.NONE);int id=wifi.addNetwork(config);if(id>=0&&wifi.enableNetwork(id,true)){wifi.reconnect();info.setText("تم طلب الاتصال بـ "+r.SSID);return;}}catch(RuntimeException ignored){}}
        wifiSettings();
    }
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==2){info.setText(result==RESULT_OK?"تمت الموافقة على طلب إضافة الشبكة؛ افحص حالة الاتصال.":"لم تكتمل إضافة الشبكة.");updateStatus();}}
    private Network getWifiNetwork(){for(Network n:connectivity.getAllNetworks()){NetworkCapabilities c=connectivity.getNetworkCapabilities(n);if(c!=null&&c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))return n;}return null;}
    private void updateStatus(){if(status==null)return;Network n=getWifiNetwork();NetworkCapabilities c=n==null?null:connectivity.getNetworkCapabilities(n);boolean captive=c!=null&&c.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL);boolean valid=c!=null&&c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);status.setText(c==null?"Wi-Fi: غير متصل":valid?"Wi-Fi: الإنترنت متاح":captive?"Wi-Fi: الهوت سبوت يتطلب تسجيل الدخول":"Wi-Fi: متصل، الإنترنت غير مؤكد");portal.setVisibility(c!=null&&!valid?View.VISIBLE:View.GONE);}
    private void openPortal(){wifiSettings();}
}
