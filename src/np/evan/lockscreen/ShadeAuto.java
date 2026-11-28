package np.evan.lockscreen;
import org.json.JSONObject;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;
/**
 * Keeps the shade matched to the wallpaper. The helper calls tick() every few seconds while Shizuku runs;
 * when the wallpaper's colours change and stay changed for two ticks, it applies a wallpaper look.
 * A manual apply or Restore turns it off, so it never fights the user's own choices.
 */
final class ShadeAuto {
 interface Colors {int[] read()throws Exception;}
 private final ShadeLab lab;private final File file;private final Colors colors;
 private String note="",pending="",failed="";
 ShadeAuto(ShadeLab lab,File file,Colors colors){this.lab=lab;this.file=file;this.colors=colors;}
 private JSONObject config(){try{return new JSONObject(new String(NativeThemeFiles.read(file),"UTF-8"));}catch(Exception e){return new JSONObject();}}
 private void write(JSONObject c)throws Exception{file.getParentFile().mkdirs();NativeThemeFiles.atomic(file,c.toString().getBytes("UTF-8"));}
 synchronized JSONObject state()throws Exception{JSONObject c=config();return new JSONObject().put("enabled",c.optBoolean("enabled")).put("slot",c.optInt("slot",0)).put("intensity",c.optInt("intensity",60)).put("note",note);}
 synchronized boolean enabled(){return config().optBoolean("enabled");}
 /** Saves the choice. Turning it on (or changing it while on) matches the wallpaper straight away. */
 synchronized String set(JSONObject j)throws Exception{
  boolean on=j.getBoolean("enabled");int slot=j.optInt("slot",0),intensity=j.optInt("intensity",60);
  if(slot<0||slot>2)throw new IllegalArgumentException("Choose one of the three wallpaper colours");if(intensity<0||intensity>100)throw new IllegalArgumentException("Intensity must be between 0 and 100");
  JSONObject c=new JSONObject().put("enabled",on).put("slot",slot).put("intensity",intensity).put("options",ShadeJson.json(ShadeJson.parse(j.getJSONObject("options"))));
  write(c);pending="";failed="";
  if(!on){note="";return "Auto-match is off. The shade keeps its current colours.";}
  String r=match(true);return r==null?"Auto-match is on. Waiting for the wallpaper's colours.":r;
 }
 synchronized void off()throws Exception{JSONObject c=config();if(c.optBoolean("enabled")){c.put("enabled",false);write(c);note="";}}
 private static String key(int[] cs,JSONObject c){StringBuilder b=new StringBuilder();for(int x:cs)b.append(String.format(Locale.US,"%06X,",x&0xFFFFFF));return b.append(c.optInt("slot")).append('/').append(c.optInt("intensity",60)).toString();}
 /** One watcher step; returns the apply message, or null when nothing changed. */
 synchronized String tick()throws Exception{return match(false);}
 private String match(boolean force)throws Exception{
  JSONObject c=config();if(!c.optBoolean("enabled"))return null;
  int[] cs=colors.read();if(cs==null||cs.length==0){note="Waiting for the wallpaper's colours.";return null;}
  String k=key(cs,c);
  if(!force){if(k.equals(c.optString("last"))||k.equals(failed))return null;if(!k.equals(pending)){pending=k;return null;}}
  pending="";
  ShadeOptions look=ShadeOptions.wallpaperLook(ShadeJson.parse(c.getJSONObject("options")),cs,c.optInt("slot"),c.optInt("intensity",60));
  try{String r=lab.apply(look);c.put("last",k).put("options",ShadeJson.json(look));write(c);failed="";note="Matched the wallpaper at "+new SimpleDateFormat("HH:mm",Locale.US).format(new Date())+".";return r;}
  catch(Exception e){failed=k;note="Couldn't match the wallpaper: "+e.getMessage();throw e;}
 }
}
