package np.evan.lockscreen;

import android.graphics.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;

/**
 * A custom Always-On Display: a native AOD layout.xml plus digit, hand and dial images drawn in Studio's fonts.
 * Checked on the RMX3521 (AOD 14.20.43): NumberClockView loads <prefix>_0..9 and <prefix>_colon from the imported
 * folder, ImageClockView loads hand images by name, AodImageView loads a .png by file name, and layout units are dp
 * at the panel's physical density. TimeView ignores typefacePath, which is why Studio fonts are drawn as images.
 */
public final class AodDesign {
 public static final List<String> CLOCKS=Arrays.asList("digits","system","analog");
 /** Finishes that suit a black, low-power screen. Photo, stencil, glass, shadow and emboss need a lit background. */
 public static final List<String> FINISHES=Arrays.asList("solid","glow","outline","neon","gradient","outlineglow","duo","chrome","holo","splittone","glitch","retro","halftone");
 public static final List<String> ALIGNS=Arrays.asList("left","center","right");
 public static final List<String> DIALS=Arrays.asList("ticks","minimal","none");
 /** Finishes the native text views can draw: one colour, a two-colour gradient, or an outline (textStroke). */
 public static final List<String> TEXT_FINISHES=Arrays.asList("solid","gradient","outline");
 /** NumberClockView draws digit images at this fraction of their pixel size (measured: 174 px source, 136 px on screen). */
 public static final double DIGIT_SCALE=0.78;
 /** AOD layout units are dp; the AOD draws at the panel's physical density (480 dpi on the RMX3521). */
 public static final double PX_PER_DP=3;
 public static final int MIN_SIZE=30,MAX_SIZE=160;
 static final String PREFIX="sd";

 public static final class Options {
  public String clock="system",font="inter",finish="gradient",align="center",dial="ticks",color="#ffffff",color2="#bba7ff",dateColor="#ffffff",dateColor2="#bba7ff",textFinish="solid";
  public int weight=800,size=80,glow=50,dateSize=16,textWeight=500;
  /** Colours follow the lock-screen wallpaper. The editor computes them; this only remembers the choice. */
  public boolean stacked=false,date=true,battery=true,notifications=true,music=true,autoColor=true;
  /** Clamp every value to what the layout and renderer accept; unknown names fall back to defaults. */
  public Options fixed(){
   Options o=new Options();o.clock=CLOCKS.contains(clock)?clock:"system";o.font=font!=null&&font.matches("[a-z]{2,20}")?font:"inter";o.finish=FINISHES.contains(finish)?finish:"solid";o.textFinish=TEXT_FINISHES.contains(textFinish)?textFinish:"solid";o.align=ALIGNS.contains(align)?align:"center";o.dial=DIALS.contains(dial)?dial:"ticks";
   o.color=hex(color,"#ffffff");o.color2=hex(color2,"#bba7ff");o.dateColor=hex(dateColor,"#ffffff");o.dateColor2=hex(dateColor2,"#bba7ff");
   o.weight=clamp(weight,100,900);o.size=clamp(size,MIN_SIZE,MAX_SIZE);o.glow=clamp(glow,0,100);o.dateSize=clamp(dateSize,10,32);o.textWeight=clamp(textWeight,100,900);
   o.stacked=stacked;o.date=date;o.battery=battery;o.notifications=notifications;o.music=music;o.autoColor=autoColor;return o;
  }
 }
 public static Options parse(org.json.JSONObject j){
  Options o=new Options();if(j==null)return o;
  o.clock=j.optString("clock",o.clock);o.font=j.optString("font",o.font);o.finish=j.optString("finish",o.finish);o.align=j.optString("align",o.align);o.dial=j.optString("dial",o.dial);
  o.color=j.optString("color",o.color);o.color2=j.optString("color2",o.color2);o.dateColor=j.optString("dateColor",o.dateColor);o.dateColor2=j.optString("dateColor2",o.dateColor2);o.textFinish=j.optString("textFinish",o.textFinish);
  o.weight=j.optInt("weight",o.weight);o.size=j.optInt("size",o.size);o.glow=j.optInt("glow",o.glow);o.dateSize=j.optInt("dateSize",o.dateSize);o.textWeight=j.optInt("textWeight",o.textWeight);
  o.autoColor=j.optBoolean("autoColor",o.autoColor);o.stacked=j.optBoolean("stacked",o.stacked);o.date=j.optBoolean("date",o.date);o.battery=j.optBoolean("battery",o.battery);o.notifications=j.optBoolean("notifications",o.notifications);o.music=j.optBoolean("music",o.music);
  return o.fixed();
 }
 public static org.json.JSONObject json(Options in)throws org.json.JSONException{
  Options o=in.fixed();return new org.json.JSONObject().put("clock",o.clock).put("font",o.font).put("finish",o.finish).put("align",o.align).put("dial",o.dial).put("color",o.color).put("color2",o.color2).put("dateColor",o.dateColor).put("dateColor2",o.dateColor2).put("textFinish",o.textFinish)
   .put("weight",o.weight).put("size",o.size).put("glow",o.glow).put("dateSize",o.dateSize).put("textWeight",o.textWeight).put("autoColor",o.autoColor).put("stacked",o.stacked).put("date",o.date).put("battery",o.battery).put("notifications",o.notifications).put("music",o.music);
 }
 static int clamp(int v,int lo,int hi){return Math.max(lo,Math.min(hi,v));}
 static String hex(String v,String fallback){return v!=null&&v.matches("#[0-9a-fA-F]{6}")?v.toUpperCase(Locale.US):fallback;}
 /** Analog dial diameter in dp: twice the digit size, kept inside the 360 dp wide screen. */
 static int dialDp(Options o){return Math.min(300,o.size*2);}

 /** The native layout. Pure, so host checks can verify it without Android. */
 public static String layout(Options in){
  Options o=in.fixed();StringBuilder x=new StringBuilder("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n");
  String gravity=o.align.equals("center")?"center":o.align;
  // The AOD centres this content and moves it around the screen for burn-in protection; top margins are ignored.
  x.append("<GroupLayout gravity=\"center\" groupLayout=\"vertical\" height=\"match_parent\" width=\"match_parent\">\n");
  x.append(" <GroupLayout gravity=\"").append(gravity).append("\" groupLayout=\"vertical\" height=\"wrap_content\" width=\"match_parent\"")
   .append(o.align.equals("left")?" marginLeft=\"28\"":o.align.equals("right")?" marginRight=\"28\"":"").append(">\n");
  switch(o.clock){
   case "digits":x.append("  <NumberClockView alignment=\"").append(o.align).append("\" direction=\"").append(o.stacked?"vertical":"horizontal").append("\" width=\"wrap_content\" height=\"wrap_content\" numberImagePrefix=\"").append(PREFIX).append("\"/>\n");break;
   case "system":x.append("  <TimeView alignment=\"").append(o.align).append("\" direction=\"horizontal\" width=\"wrap_content\" height=\"wrap_content\" linearGradientStart=\"lt\" linearGradientEnd=\"rb\" linearGradientColors=\"").append(o.color).append('|').append(o.finish.equals("gradient")||o.finish.equals("splittone")||o.finish.equals("duo")?o.color2:o.color)
    .append("\" textSize=\"").append(Math.round(o.size*.75f)).append("\" textWidget=\"").append(o.weight).append("\" supportTextThickness=\"true\" textStroke=\"").append(o.finish.equals("outline")).append("\" defaultTextType=\"").append(o.stacked?"vertical":"horizontal").append("\" supportGradientColors=\"true\" typefacePath=\"normal\"/>\n");break;
   default:{int d=dialDp(o);x.append("  <GroupLayout gravity=\"center\" groupLayout=\"overlay\" height=\"").append(d).append("\" width=\"").append(d).append("\">\n");
    if(!o.dial.equals("none"))x.append("   <AodImageView width=\"").append(d).append("\" height=\"").append(d).append("\" imageName=\"dial.png\"/>\n");
    x.append("   <ImageClockView width=\"").append(d).append("\" height=\"").append(d).append("\" hourHandName=\"hand_hour\" minuteHandName=\"hand_minute\" centerName=\"hand_center\" imageOrder=\"hour|minute|center\"/>\n  </GroupLayout>\n");}
  }
  String colors=o.dateColor+"|"+(o.textFinish.equals("gradient")?o.dateColor2:o.dateColor),text=" alignment=\""+o.align+"\" direction=\"horizontal\" width=\"wrap_content\" height=\"wrap_content\" textSize=\""+o.dateSize+"\" textWidget=\""+o.textWeight+"\" supportTextThickness=\"true\" textStroke=\""+o.textFinish.equals("outline")+"\" typefacePath=\"normal\" linearGradientStart=\"lt\" linearGradientEnd=\"rb\" supportGradientColors=\"true\" linearGradientColors=\""+colors+"\"";
  if(o.date)x.append("  <DateView").append(text).append(" marginTop=\"8\" supportVisiableDate=\"true\" visibility=\"visiable\"/>\n");
  if(o.music)x.append("  <AodMediaView").append(text).append(" marginTop=\"4\" maxWidth=\"240\" supportVisiableMedia=\"true\" visibility=\"visiable\"/>\n");
  if(o.battery)x.append("  <BatteryView").append(text).append(" marginTop=\"4\" showPercent=\"true\" supportVisiableBattery=\"true\"/>\n");
  if(o.notifications)x.append("  <GroupLayout height=\"wrap_content\" width=\"wrap_content\" groupLayout=\"horizontal\" gravity=\"").append(gravity).append("\" marginTop=\"16\">\n   <NotificationView width=\"wrap_content\" height=\"wrap_content\" linearGradientStart=\"lt\" linearGradientEnd=\"rb\" supportVisiableNotification=\"true\" supportGradientColors=\"true\" linearGradientColors=\"").append(colors).append("\" visibility=\"visiable\"/>\n  </GroupLayout>\n");
  return x.append(" </GroupLayout>\n</GroupLayout>\n").toString();
 }

 /** Names of the image files a layout needs, in a stable order. */
 public static List<String> images(Options in){
  Options o=in.fixed();List<String> names=new ArrayList<>();
  if(o.clock.equals("digits")){for(int d=0;d<10;d++)names.add(PREFIX+"_"+d+".png");names.add(PREFIX+"_colon.png");}
  if(o.clock.equals("analog")){names.add("hand_hour.png");names.add("hand_minute.png");names.add("hand_center.png");if(!o.dial.equals("none"))names.add("dial.png");}
  return names;
 }

 /** layout.xml and every image, ready to zip. Runs on the phone (needs Android graphics and Studio's fonts). */
 public static Map<String,byte[]> render(Options in)throws Exception{
  Options o=in.fixed();Map<String,byte[]> files=new LinkedHashMap<>();files.put("layout.xml",layout(o).getBytes("UTF-8"));
  int ink=Color.parseColor(o.color),ink2=Color.parseColor(o.color2);
  if(o.clock.equals("digits")){
   StudioTheme.Spec spec=new StudioTheme.Spec(new org.json.JSONObject().put("font",o.font).put("weight",o.weight).put("finish",o.finish).put("glow",o.glow).put("color",o.color).put("color2",o.color2));
   // Draw at the size the AOD will show, so digits stay sharp: cell height on screen = size dp.
   int h=(int)Math.ceil(o.size*PX_PER_DP/DIGIT_SCALE);double text=h/1.3;boolean halo=o.finish.contains("glow")||o.finish.equals("neon");
   float widest=0;for(int d=0;d<10;d++)widest=Math.max(widest,StudioTheme.measure(spec,""+d,text));
   int pad=(int)Math.ceil(text*(halo?.12:.04)),w=(int)Math.ceil(widest)+2*pad,cw=(int)Math.ceil(StudioTheme.measure(spec,":",text))+2*pad;
   for(int d=0;d<10;d++)files.put(PREFIX+"_"+d+".png",png(StudioTheme.glyph(spec,""+d,ink,ink2,text,w,h)));
   files.put(PREFIX+"_colon.png",png(StudioTheme.glyph(spec,":",ink,ink2,text,cw,h)));
  }
  if(o.clock.equals("analog")){
   int px=(int)Math.round(dialDp(o)*PX_PER_DP);boolean halo=o.finish.contains("glow")||o.finish.equals("neon");float blur=halo?px*(.01f+.03f*o.glow/100f):0;
   files.put("hand_hour.png",png(hand(px,.27f,.036f,ink,blur)));
   files.put("hand_minute.png",png(hand(px,.41f,.024f,o.finish.equals("solid")?ink:ink2,blur)));
   Bitmap c=Bitmap.createBitmap(px,px,Bitmap.Config.ARGB_8888);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(ink2);new Canvas(c).drawCircle(px/2f,px/2f,px*.03f,p);p.setColor(0xff000000);new Canvas(c).drawCircle(px/2f,px/2f,px*.012f,p);files.put("hand_center.png",png(c));
   if(!o.dial.equals("none"))files.put("dial.png",png(dial(px,o.dial,ink,blur)));
  }
  return files;
 }
 private static Bitmap hand(int px,float length,float width,int ink,float blur){
  Bitmap b=Bitmap.createBitmap(px,px,Bitmap.Config.ARGB_8888);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(ink);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(px*width);if(blur>0)p.setShadowLayer(blur,0,0,ink);
  // The engine rotates the whole image about its centre, with 12 o'clock pointing up.
  new Canvas(b).drawLine(px/2f,px/2f+px*.04f,px/2f,px/2f-px*length,p);return b;
 }
 private static Bitmap dial(int px,String style,int ink,float blur){
  Bitmap b=Bitmap.createBitmap(px,px,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(ink);p.setStrokeCap(Paint.Cap.ROUND);if(blur>0)p.setShadowLayer(blur,0,0,ink);
  float r=px*.47f;
  for(int i=0;i<(style.equals("minimal")?4:12);i++){
   int step=style.equals("minimal")?3:1;boolean major=(i*step)%3==0;double a=Math.toRadians(i*step*30);
   p.setAlpha(major?230:140);p.setStrokeWidth(px*(major?.022f:.012f));float inner=r-px*(major?.07f:.04f);
   c.drawLine(px/2f+(float)(Math.sin(a)*inner),px/2f-(float)(Math.cos(a)*inner),px/2f+(float)(Math.sin(a)*r),px/2f-(float)(Math.cos(a)*r),p);
  }
  return b;
 }
 private static byte[] png(Bitmap b)throws IOException{try{ByteArrayOutputStream o=new ByteArrayOutputStream();if(!b.compress(Bitmap.CompressFormat.PNG,100,o))throw new IOException("Image encoding failed");return o.toByteArray();}finally{b.recycle();}}
 public static byte[] zip(Map<String,byte[]> files)throws IOException{ByteArrayOutputStream o=new ByteArrayOutputStream();try(ZipOutputStream z=new ZipOutputStream(o)){for(Map.Entry<String,byte[]> e:files.entrySet()){z.putNextEntry(new ZipEntry(e.getKey()));z.write(e.getValue());z.closeEntry();}}return o.toByteArray();}
}
