package android.content;
import android.net.Uri;import java.util.*;
public class Intent {
 public static final String ACTION_VIEW="view",ACTION_SENDTO="sendto",ACTION_INSERT="insert",ACTION_SEND="send",EXTRA_TEXT="text";
 public final String action;public final Uri uri;public final Map<String,Object> extras=new HashMap<>();
 public Intent(String action){this(action,null);}public Intent(String action,Uri uri){this.action=action;this.uri=uri;}
 public Intent putExtra(String key,String value){extras.put(key,value);return this;}
 public Intent putExtra(String key,long value){extras.put(key,value);return this;}
 public Intent setType(String type){return this;}public static Intent createChooser(Intent intent,String title){return intent;}
}
