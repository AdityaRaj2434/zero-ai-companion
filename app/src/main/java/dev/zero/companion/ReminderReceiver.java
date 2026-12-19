package dev.zero.companion;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import org.json.*;
import java.util.Random;

/** Inexact local reminders. Survive app closure and are restored after reboot. */
public class ReminderReceiver extends BroadcastReceiver {
    static final String CHANNEL = "zero-reminders";
    static PendingIntent pending(Context c, int id) {
        return PendingIntent.getBroadcast(c, id, new Intent(c, ReminderReceiver.class).setAction("dev.zero.REMINDER").putExtra("id", id),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    static void schedule(Context c, int id, long at) {
        AlarmManager manager = (AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(c, id));
    }
    static void channel(Context c) {
        NotificationManager n = (NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
        n.createNotificationChannel(new NotificationChannel(CHANNEL, "Zero reminders", NotificationManager.IMPORTANCE_DEFAULT));
    }
    static JSONArray list(Context c) throws Exception {
        return new JSONArray(new Vault(c).get("reminders", "[]"));
    }
    static void restore(Context c) throws Exception {
        JSONArray items=list(c);
        for(int i=0;i<items.length();i++) {
            JSONObject item=items.getJSONObject(i);
            schedule(c,item.getInt("id"),Math.max(System.currentTimeMillis()+5000,item.getLong("at")));
        }
    }
    static JSONObject add(Context c, String title, int minutes) throws Exception {
        synchronized(Vault.class) {
            if (minutes < 1 || minutes > 10080) throw new IllegalArgumentException("Choose 1 to 10,080 minutes.");
            JSONArray items = list(c);
            if (items.length() >= 30) throw new IllegalArgumentException("You already have 30 reminders. Remove one first.");
            int id = new Random().nextInt(Integer.MAX_VALUE - 1) + 1;
            long at = System.currentTimeMillis() + minutes * 60000L;
            JSONObject item = new JSONObject().put("id", id).put("title", title).put("at", at);
            schedule(c, id, at);
            items.put(item);
            try { new Vault(c).put("reminders", items.toString()); }
            catch (Exception e) { ((AlarmManager)c.getSystemService(Context.ALARM_SERVICE)).cancel(pending(c,id)); throw e; }
            return item;
        }
    }
    static void remove(Context c, int id) throws Exception {
        synchronized(Vault.class) {
            ((AlarmManager)c.getSystemService(Context.ALARM_SERVICE)).cancel(pending(c,id));
            JSONArray items=list(c), kept=new JSONArray();
            for(int i=0;i<items.length();i++) if(items.getJSONObject(i).getInt("id")!=id) kept.put(items.getJSONObject(i));
            new Vault(c).put("reminders",kept.toString());
        }
    }
    @Override public void onReceive(Context c, Intent intent) {
        try {
            if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
                restore(c);
                return;
            }
            if (!"dev.zero.REMINDER".equals(intent.getAction())) return;
            int id=intent.getIntExtra("id",-1);
            JSONArray items=list(c);
            JSONObject match=null;
            for(int i=0;i<items.length();i++) if(items.getJSONObject(i).getInt("id")==id) match=items.getJSONObject(i);
            if(match==null) return;
            channel(c);
            if(Build.VERSION.SDK_INT<33 || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED) {
                PendingIntent open=PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class),PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
                Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_zero).setContentTitle("Zero · a little reminder")
                    .setContentText(match.getString("title")).setStyle(new Notification.BigTextStyle().bigText(match.getString("title")))
                    .setContentIntent(open).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build();
                ((NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(id,n);
            }
            remove(c,id);
        } catch(Exception ignored) { /* Never log private reminder content. */ }
    }
}
