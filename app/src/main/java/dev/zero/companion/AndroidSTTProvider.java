package dev.zero.companion;
import android.content.*;import android.os.*;import android.speech.*;import java.util.*;
/** Uses the installed recognizer; automatic switching depends on API 34+ and provider support. */
final class AndroidSTTProvider implements STTProvider {
 private final Context context;private SpeechRecognizer recognizer;private long epoch;
 AndroidSTTProvider(Context context){this.context=context;}
 public void start(String language,Listener listener){
  cancel();final long current=++epoch;
  if(!SpeechRecognizer.isRecognitionAvailable(context)){listener.error(language.equals("hi")?"इस फ़ोन पर वॉइस पहचान उपलब्ध नहीं है। आप लिख सकते हैं।":"Speech recognition is unavailable on this phone. You can type instead.");return;}
  try{recognizer=SpeechRecognizer.createSpeechRecognizer(context);}catch(Exception e){listener.error(language.equals("hi")?"वॉइस सेवा शुरू नहीं हो पाई। आप लिखकर भेज सकते हैं।":"The speech service could not start. You can type instead.");return;}
  recognizer.setRecognitionListener(new RecognitionListener(){
   private String detected=null;
   private boolean active(){return current==epoch;}
   public void onReadyForSpeech(Bundle b){if(active())listener.state("listening");}public void onBeginningOfSpeech(){}public void onRmsChanged(float v){}public void onBufferReceived(byte[] b){}
   public void onEndOfSpeech(){if(active())listener.state("thinking");}public void onPartialResults(Bundle b){}public void onEvent(int type,Bundle b){}
   public void onLanguageDetection(Bundle b){if(active()&&Build.VERSION.SDK_INT>=34)detected=b.getString(SpeechRecognizer.DETECTED_LANGUAGE);}
   public void onError(int error){if(!active())return;epoch++;if(error==SpeechRecognizer.ERROR_NO_MATCH||error==SpeechRecognizer.ERROR_SPEECH_TIMEOUT){listener.error(LanguagePolicy.clarification(language));return;}listener.error(language.equals("hi")?"वॉइस पहचान नहीं हो पाई। इंटरनेट, माइक्रोफ़ोन अनुमति और फ़ोन की भाषा सुविधा जाँचें, या लिखकर भेजें।":"Speech recognition failed. Check internet, microphone permission and your phone's language support, or type instead.");}
   public void onResults(Bundle b){if(!active())return;epoch++;ArrayList<String> words=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);float[] scores=b.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES);Float confidence=scores!=null&&scores.length>0&&scores[0]>=0&&scores[0]<=1?scores[0]:null;String text=words!=null&&!words.isEmpty()?words.get(0):"";if(text.trim().isEmpty()||LanguagePolicy.lowConfidence(confidence)){listener.error(LanguagePolicy.clarification(language));return;}listener.result(text,detected,confidence);}
  });
  Intent request=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1).putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,false);
  // Do not force input to the selected response language. Older recognizers use their own default.
  if(Build.VERSION.SDK_INT>=34)request.putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_DETECTION,true).putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_SWITCH,RecognizerIntent.LANGUAGE_SWITCH_BALANCED);
  try{recognizer.startListening(request);}catch(Exception e){epoch++;listener.error(language.equals("hi")?"माइक्रोफ़ोन शुरू नहीं हो पाया। फिर कोशिश करें या लिखकर भेजें।":"Could not start the microphone. Try again or type instead.");}
 }
 public void stop(){if(recognizer!=null)recognizer.stopListening();}
 public void cancel(){epoch++;if(recognizer!=null){recognizer.cancel();recognizer.destroy();recognizer=null;}}
 public void close(){cancel();}
}
