package android.net;
public class Uri {
 private final String value;private Uri(String value){this.value=value;}
 public static Uri parse(String value){return new Uri(value);}public static String encode(String value){try{return java.net.URLEncoder.encode(value,"UTF-8");}catch(Exception e){throw new RuntimeException(e);}}
 public String toString(){return value;}
}
