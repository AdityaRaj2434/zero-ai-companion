package android.content;
public class Context {
 public static final String NOTIFICATION_SERVICE="notification";
 public Object getSystemService(String name){return new android.app.NotificationManager();}
 public int checkSelfPermission(String permission){return 0;}
}
