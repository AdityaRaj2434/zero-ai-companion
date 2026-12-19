package dev.zero.companion;
import org.json.*;
import java.util.*;

/** Compact slang/Hinglish lexicon retrieval (RAG-style): token-overlap top-k hints for prompts.
 *  Data is distilled from open-licensed samples; see datasets/DATASETS.md in the build log. */
final class Lexicon {
    static JSONArray hints(JSONObject lexicon,String query,int cap)throws JSONException{
        JSONArray out=new JSONArray();if(lexicon==null||query==null)return out;
        Set<String> tokens=new HashSet<>(Arrays.asList(query.toLowerCase(Locale.ROOT).split("[^a-z0-9\u0900-\u097F]+")));
        tokens.remove("");
        List<Object[]> scored=new ArrayList<>();
        for(String section:new String[]{"slang","hinglishPhrases","emotionCues","intentExamples"}){
            JSONArray items=lexicon.optJSONArray(section);if(items==null)continue;
            for(int i=0;i<items.length();i++){
                JSONObject item=items.optJSONObject(i);if(item==null)continue;
                String hay=item.toString().toLowerCase(Locale.ROOT);int score=0;
                for(String token:tokens)if(token.length()>2&&hay.contains(token))score++;
                if(score>0)scored.add(new Object[]{score,item});
            }
        }
        scored.sort((a,b)->Integer.compare((Integer)b[0],(Integer)a[0]));
        for(Object[] entry:scored){if(out.length()>=cap)break;out.put(entry[1]);}
        return out;
    }
}
