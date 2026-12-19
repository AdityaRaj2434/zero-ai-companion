package android.provider;
public class CalendarContract {
 public static final String EXTRA_EVENT_BEGIN_TIME="begin",EXTRA_EVENT_END_TIME="end";
 public static class Events {public static final android.net.Uri CONTENT_URI=android.net.Uri.parse("content://calendar/events");public static final String TITLE="title";}
}
