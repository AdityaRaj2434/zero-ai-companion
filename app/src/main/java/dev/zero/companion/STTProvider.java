package dev.zero.companion;
/** App-owned speech contract; unavailable confidence/language must remain unknown. */
interface STTProvider {
 interface Listener {void state(String state);void result(String text,String detectedLanguage,Float confidence);void error(String message);}
 void start(String responseLanguage,Listener listener);void stop();void cancel();void close();
}
