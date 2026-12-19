package android.app;
public class Activity extends android.content.Context {
 public android.content.Intent opened;public int openCount;
 public void startActivity(android.content.Intent intent){opened=intent;openCount++;}
}
