package np.evan.lockscreen;

import android.graphics.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;

/**
 * A custom Always-On Display: a native AOD layout.xml plus digit, hand, dial and picture images.
 * Checked on the RMX3521 (AOD 14.20.43): NumberClockView loads <prefix>_0..9 and <prefix>_colon from the imported
 * folder, ImageClockView loads hand images by name, AodImageView loads a .png by file name, and layout units are dp
 * at the panel's physical density. TimeView ignores typefacePath; typefaceAsset names a font inside the AOD app,
 * as the stock styles use it. The AOD centres the content and moves it for burn-in protection.
 * Every other element and attribute here is one the stock layouts in the same AOD app use.
 */
public final class AodDesign {
 public static final List<String> CLOCKS=Arrays.asList("digits","system","analog");
 /** Finishes that suit a black, low-power screen. Photo, stencil, glass, shadow and emboss need a lit background. */
 public static final List<String> FINISHES=Arrays.asList("solid","glow","outline","neon","gradient","outlineglow","duo","chrome","holo","splittone","glitch","retro","halftone");
 public static final List<String> ALIGNS=Arrays.asList("left","center","right");
 public static final List<String> DIALS=Arrays.asList("ticks","minimal","none");
 /** Finishes the native text views can draw: one colour, a two-colour gradient, or an outline (textStroke). */
 public static final List<String> TEXT_FINISHES=Arrays.asList("solid","gradient","outline");
 public static final List<String> PICTURES=Arrays.asList("none","image","subject");
 /**
  * Fonts bundled in the AOD app (assets/), loadable with typefaceAsset. {file, name, digits-only}.
  * The helper checks each one exists in the installed AOD app before importing.
  */
 public static final String[][] AOD_FONTS={
  {"OplusSans2.14_No.ttf","OPlus Sans numbers","1"},
  {"OPlusSans2.0_ClockGX.ttf","OPlus Clock","1"},
  {"OPlusSans2.0_ClockPGX.ttf","OPlus Clock P","1"},
  {"OPlusSans3.0_No_Designer-Light.ttf","OPlus Sans 3 Light","1"},
  {"oplussans3_no_designer_bold.ttf","OPlus Sans 3 Bold","1"},
  {"neuehaasgrotdispround15xxthin.otf","Haas Round Hairline","0"},
  {"neuehaasgrotdispround25xthin.otf","Haas Round Extra Thin","0"},
  {"neuehaasgrotdispround35thin.otf","Haas Round Thin","0"},
  {"nhg_text_45lt.ttf","Haas Text Light","0"},
  {"red_font_text_45lt.ttf","Red Text Light","0"},
  {"robotoregular.ttf","Roboto","0"},
  {"robotobold.ttf","Roboto Bold","0"}
 };
 /** Date patterns offered as presets; any pattern made of these letters and separators is accepted. */
 public static final String DATE_PATTERN="[A-Za-z ,./:'·\\-]{1,40}";
 /** NumberClockView draws digit images at this fraction of their pixel size (measured: 174 px source, 136 px on screen). */
 public static final double DIGIT_SCALE=0.78;
 /** AOD layout units are dp; the AOD draws at the panel's physical density (480 dpi on the RMX3521). */
 public static final double PX_PER_DP=3;
 public static final int MIN_SIZE=30,MAX_SIZE=160;
 static final String PREFIX="sd";
 /** Tens-of-hours digits drawn over a black copy of the 0, so they hide the fixed 0 beneath them (0-2 covers 12 and 24-hour time). */
 static final String TENS="zt";

 public static final class Options {
  public String clock="system",font="inter",finish="gradient",align="center",dial="ticks",color="#ffffff",color2="#bba7ff",dateColor="#ffffff",dateColor2="#bba7ff",textFinish="solid";
  /** AOD-app font files for the phone-font clock and for the text lines; empty means the AOD's default font. */
  public String typeface="",textTypeface="",dateFormat="",message="",picture="none";
  public int weight=800,size=80,glow=50,dateSize=16,textWeight=500,stretchX=100,stretchY=100,spacing=0,messageSize=18,pictureSize=96,pictureLight=70;
  /** Colours follow the lock-screen wallpaper. The editor computes them; this only remembers the choice. */
  public boolean stacked=false,date=true,battery=true,notifications=true,music=true,autoColor=true,uv=false,cards=false,slices=false,messageTop=false,pictureTop=true;
  /** Depth subject drawn full screen where the lock screen draws it, with the clock over it (the stock portrait AOD's structure). */
  public boolean pictureFull=true;
  /**
   * Two-digit hour (05:42). The font clock uses TimeView hourDigit="2". Studio-font digits switch from NumberClockView
   * (always h:mm in 12-hour time) to four TimeImageView digits, with the hour's tens digit over a fixed 0 (see layout()).
   */
  public boolean zeroHour=true;
  /** Studio digit and colon image sizes in px, set by render(); not stored. */
  public int digitW,digitH,colonW;
  /** Picture size in dp, set by render() from the image's aspect ratio; not stored. */
  public int pictureW,pictureH;
  /** Full-screen mode: the clock group's top in dp, from the lock-screen clock position; set by render(), not stored. */
  public int clockTop=-1;
  /** Clamp every value to what the layout and renderer accept; unknown names fall back to defaults. */
  public Options fixed(){
   Options o=new Options();o.clock=CLOCKS.contains(clock)?clock:"system";o.font=font!=null&&font.matches("[a-z]{2,20}")?font:"inter";o.finish=FINISHES.contains(finish)?finish:"solid";o.textFinish=TEXT_FINISHES.contains(textFinish)?textFinish:"solid";o.align=ALIGNS.contains(align)?align:"center";o.dial=DIALS.contains(dial)?dial:"ticks";o.picture=PICTURES.contains(picture)?picture:"none";
   o.color=hex(color,"#ffffff");o.color2=hex(color2,"#bba7ff");o.dateColor=hex(dateColor,"#ffffff");o.dateColor2=hex(dateColor2,"#bba7ff");
   o.typeface=aodFont(typeface,true);o.textTypeface=aodFont(textTypeface,false);o.dateFormat=dateFormat!=null&&dateFormat.trim().matches(DATE_PATTERN)?dateFormat.trim():"";o.message=clean(message);
   o.weight=clamp(weight,100,900);o.size=clamp(size,MIN_SIZE,MAX_SIZE);o.glow=clamp(glow,0,100);o.dateSize=clamp(dateSize,10,32);o.textWeight=clamp(textWeight,100,900);
   o.stretchX=clamp(stretchX,50,200);o.stretchY=clamp(stretchY,50,200);o.spacing=clamp(spacing,0,40);o.messageSize=clamp(messageSize,10,40);o.pictureSize=clamp(pictureSize,32,240);o.pictureLight=clamp(pictureLight,15,100);
   o.stacked=stacked;o.date=date;o.battery=battery;o.notifications=notifications;o.music=music;o.autoColor=autoColor;o.uv=uv;o.cards=cards;o.slices=slices;o.messageTop=messageTop;o.pictureTop=pictureTop;o.pictureFull=pictureFull;o.zeroHour=zeroHour;
   o.pictureW=clamp(pictureW,0,360);o.pictureH=clamp(pictureH,0,360);o.clockTop=clockTop<0?-1:clamp(clockTop,0,700);o.digitW=clamp(digitW,0,2000);o.digitH=clamp(digitH,0,2000);o.colonW=clamp(colonW,0,2000);return o;
  }
 }
 /** A bundled AOD font file name, or "" when unknown; text lines may not use digits-only fonts. */
 static String aodFont(String file,boolean clock){if(file!=null)for(String[] f:AOD_FONTS)if(f[0].equals(file)&&(clock||f[2].equals("0")))return file;return "";}
 /** One line of the user's own text: no control characters, at most 80 characters. */
 static String clean(String s){if(s==null)return "";StringBuilder b=new StringBuilder();s.codePoints().filter(c->!Character.isISOControl(c)).forEach(b::appendCodePoint);String t=b.toString().trim();return t.length()>80?t.substring(0,80):t;}
 static String esc(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&apos;");}
 public static Options parse(org.json.JSONObject j){
  Options o=new Options();if(j==null)return o;
  o.clock=j.optString("clock",o.clock);o.font=j.optString("font",o.font);o.finish=j.optString("finish",o.finish);o.align=j.optString("align",o.align);o.dial=j.optString("dial",o.dial);
  o.color=j.optString("color",o.color);o.color2=j.optString("color2",o.color2);o.dateColor=j.optString("dateColor",o.dateColor);o.dateColor2=j.optString("dateColor2",o.dateColor2);o.textFinish=j.optString("textFinish",o.textFinish);
  o.typeface=j.optString("typeface",o.typeface);o.textTypeface=j.optString("textTypeface",o.textTypeface);o.dateFormat=j.optString("dateFormat",o.dateFormat);o.message=j.optString("message",o.message);o.picture=j.optString("picture",o.picture);
  o.weight=j.optInt("weight",o.weight);o.size=j.optInt("size",o.size);o.glow=j.optInt("glow",o.glow);o.dateSize=j.optInt("dateSize",o.dateSize);o.textWeight=j.optInt("textWeight",o.textWeight);
  o.stretchX=j.optInt("stretchX",o.stretchX);o.stretchY=j.optInt("stretchY",o.stretchY);o.spacing=j.optInt("spacing",o.spacing);o.messageSize=j.optInt("messageSize",o.messageSize);o.pictureSize=j.optInt("pictureSize",o.pictureSize);o.pictureLight=j.optInt("pictureLight",o.pictureLight);
  o.autoColor=j.optBoolean("autoColor",o.autoColor);o.stacked=j.optBoolean("stacked",o.stacked);o.zeroHour=j.optBoolean("zeroHour",o.zeroHour);o.date=j.optBoolean("date",o.date);o.battery=j.optBoolean("battery",o.battery);o.notifications=j.optBoolean("notifications",o.notifications);o.music=j.optBoolean("music",o.music);
  o.uv=j.optBoolean("uv",o.uv);o.cards=j.optBoolean("cards",o.cards);o.slices=j.optBoolean("slices",o.slices);o.messageTop=j.optBoolean("messageTop",o.messageTop);o.pictureTop=j.optBoolean("pictureTop",o.pictureTop);o.pictureFull=j.optBoolean("pictureFull",o.pictureFull);
  return o.fixed();
 }
 public static org.json.JSONObject json(Options in)throws org.json.JSONException{
  Options o=in.fixed();return new org.json.JSONObject().put("clock",o.clock).put("font",o.font).put("finish",o.finish).put("align",o.align).put("dial",o.dial).put("color",o.color).put("color2",o.color2).put("dateColor",o.dateColor).put("dateColor2",o.dateColor2).put("textFinish",o.textFinish)
   .put("typeface",o.typeface).put("textTypeface",o.textTypeface).put("dateFormat",o.dateFormat).put("message",o.message).put("picture",o.picture)
   .put("weight",o.weight).put("size",o.size).put("glow",o.glow).put("dateSize",o.dateSize).put("textWeight",o.textWeight).put("stretchX",o.stretchX).put("stretchY",o.stretchY).put("spacing",o.spacing).put("messageSize",o.messageSize).put("pictureSize",o.pictureSize).put("pictureLight",o.pictureLight)
   .put("autoColor",o.autoColor).put("stacked",o.stacked).put("zeroHour",o.zeroHour).put("date",o.date).put("battery",o.battery).put("notifications",o.notifications).put("music",o.music).put("uv",o.uv).put("cards",o.cards).put("slices",o.slices).put("messageTop",o.messageTop).put("pictureTop",o.pictureTop).put("pictureFull",o.pictureFull);
 }
 /** The depth subject is shown full screen at its lock-screen position, once render() has placed the clock. */
 static boolean full(Options o){return o.picture.equals("subject")&&o.pictureFull&&o.clockTop>=0;}
 static int clamp(int v,int lo,int hi){return Math.max(lo,Math.min(hi,v));}
 static String hex(String v,String fallback){return v!=null&&v.matches("#[0-9a-fA-F]{6}")?v.toUpperCase(Locale.US):fallback;}
 static String fmt(double v){return String.format(Locale.US,"%.2f",v);}
 /** Analog dial diameter in dp: twice the digit size, kept inside the 360 dp wide screen. */
 static int dialDp(Options o){return Math.min(300,o.size*2);}
 /** Fonts the layout asks the AOD app for; the helper checks they exist before importing. */
 public static List<String> fonts(String xml){List<String> out=new ArrayList<>();java.util.regex.Matcher m=java.util.regex.Pattern.compile("typefaceAsset=\"([^\"]*)\"").matcher(xml);while(m.find())if(!out.contains(m.group(1)))out.add(m.group(1));return out;}

 /** The native layout. Pure, so host checks can verify it without Android. */
 public static String layout(Options in){
  Options o=in.fixed();StringBuilder x=new StringBuilder("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n");
  String gravity=o.align.equals("center")?"center":o.align,zoom=" zoomX=\""+fmt(o.stretchX/100d)+"\" zoomY=\""+fmt(o.stretchY/100d)+"\"";
  boolean full=full(o);
  if(full){
   // The stock portrait AOD's structure: a full-screen picture from the imported folder, then the clock group on top of it.
   // Wallpaper flags are off so the AOD never changes the home or lock wallpaper.
   x.append("<PortraitLayout id=\"id_portrait_layout\" gravity=\"top\" groupLayout=\"overlay\" height=\"match_parent\" width=\"match_parent\" styleType=\"portrait\" supportSetLauncherWallpaper=\"false\" supportSetToLockWallpaper=\"false\">\n");
   x.append(" <PortraitImageView id=\"id_portrait_image\" width=\"match_parent\" height=\"match_parent\" imageName=\"canvas_aod.png\"/>\n");
   x.append(" <GroupLayout id=\"clock_layout\" gravity=\"").append(gravity).append("\" marginTop=\"").append(o.clockTop).append("\" paddingLeft=\"28\" paddingRight=\"28\" groupLayout=\"vertical\" height=\"wrap_content\" width=\"match_parent\">\n");
  }else{
   // The AOD centres this content and moves it around the screen for burn-in protection; top margins are ignored.
   x.append("<GroupLayout gravity=\"center\" groupLayout=\"vertical\" height=\"match_parent\" width=\"match_parent\">\n");
   x.append(" <GroupLayout gravity=\"").append(gravity).append("\" groupLayout=\"vertical\" height=\"wrap_content\" width=\"match_parent\"")
    .append(o.align.equals("left")?" marginLeft=\"28\"":o.align.equals("right")?" marginRight=\"28\"":"").append(">\n");
  }
  String colors=o.dateColor+"|"+(o.textFinish.equals("gradient")?o.dateColor2:o.dateColor),face=o.textTypeface.isEmpty()?" typefacePath=\"normal\"":" typefaceAsset=\""+o.textTypeface+"\"";
  String common=" alignment=\""+o.align+"\" direction=\"horizontal\" width=\"wrap_content\" height=\"wrap_content\" textWidget=\""+o.textWeight+"\" supportTextThickness=\"true\" textStroke=\""+o.textFinish.equals("outline")+"\""+face+" linearGradientStart=\"lt\" linearGradientEnd=\"rb\" supportGradientColors=\"true\" linearGradientColors=\""+colors+"\"",text=common+" textSize=\""+o.dateSize+"\"";
  if(o.pictureTop)picture(x,o,"0","12");
  if(o.messageTop)message(x,o,common,"0","10");
  switch(o.clock){
   case "digits":if(o.zeroHour&&o.digitW>0&&o.digitH>0){digits(x,o,gravity);break;}x.append("  <NumberClockView alignment=\"").append(o.align).append("\" direction=\"").append(o.stacked?"vertical":"horizontal").append("\" width=\"wrap_content\" height=\"wrap_content\" numberImagePrefix=\"").append(PREFIX).append("\"").append(zoom).append("/>\n");break;
   case "system":x.append("  <TimeView alignment=\"").append(o.align).append("\" direction=\"horizontal\" width=\"wrap_content\" height=\"wrap_content\" linearGradientStart=\"lt\" linearGradientEnd=\"rb\" linearGradientColors=\"").append(o.color).append('|').append(o.finish.equals("gradient")?o.color2:o.color)
    .append("\" textSize=\"").append(Math.round(o.size*.75f)).append("\" textWidget=\"").append(o.weight).append("\" supportTextThickness=\"true\" textStroke=\"").append(o.finish.equals("outline")).append("\" defaultTextType=\"").append(o.stacked?"vertical":"horizontal").append(o.zeroHour?"\" hourDigit=\"2":"")
    .append("\" supportGradientColors=\"true\"").append(o.typeface.isEmpty()?" typefacePath=\"normal\"":" typefaceAsset=\""+o.typeface+"\"").append(o.spacing>0?" letterSpacing=\""+fmt(o.spacing/100d)+"\" supportLetterSpace=\"true\"":"").append(zoom).append("/>\n");break;
   default:{int d=dialDp(o);x.append("  <GroupLayout gravity=\"center\" groupLayout=\"overlay\" height=\"").append(d).append("\" width=\"").append(d).append("\"").append(zoom).append(">\n");
    if(!o.dial.equals("none"))x.append("   <AodImageView width=\"").append(d).append("\" height=\"").append(d).append("\" imageName=\"dial.png\"/>\n");
    x.append("   <ImageClockView width=\"").append(d).append("\" height=\"").append(d).append("\" hourHandName=\"hand_hour\" minuteHandName=\"hand_minute\" centerName=\"hand_center\" imageOrder=\"hour|minute|center\"/>\n  </GroupLayout>\n");}
  }
  if(o.date)x.append("  <DateView").append(text).append(o.dateFormat.isEmpty()?"":" dateFormat=\""+esc(o.dateFormat)+"\"").append(" marginTop=\"8\" supportVisiableDate=\"true\" visibility=\"visiable\"/>\n");
  if(o.uv)x.append("  <AodUvTextView").append(text).append(" marginTop=\"4\" supportVisibleUV=\"true\" visibility=\"visiable\"/>\n");
  if(o.music)x.append("  <AodMediaView").append(text).append(" marginTop=\"4\" maxWidth=\"240\" supportVisiableMedia=\"true\" visibility=\"visiable\"/>\n");
  if(o.battery)x.append("  <BatteryView").append(text).append(" marginTop=\"4\" showPercent=\"true\" supportVisiableBattery=\"true\"/>\n");
  if(o.slices)x.append("  <OpSliceViewGroup alignment=\"").append(o.align).append("\" width=\"wrap_content\" height=\"wrap_content\" marginTop=\"12\"/>\n");
  if(!o.messageTop)message(x,o,common,"12","0");
  if(o.cards)x.append("  <AodSceneView fillAlpha=\"false\" alignment=\"").append(o.align).append("\" direction=\"horizontal\" textSize=\"14\" textWidget=\"").append(o.textWeight).append("\" linearGradientStart=\"lt\" linearGradientEnd=\"rb\" linearGradientColors=\"").append(colors).append("\" supportGradientColors=\"false\" supportTextThickness=\"true\" height=\"62\" width=\"wrap_content\" marginTop=\"16\" layoutTag=\"info\"/>\n");
  if(!o.pictureTop)picture(x,o,"16","0");
  if(o.notifications)x.append("  <GroupLayout height=\"wrap_content\" width=\"wrap_content\" groupLayout=\"horizontal\" gravity=\"").append(gravity).append("\" marginTop=\"16\">\n   <NotificationView width=\"wrap_content\" height=\"wrap_content\" linearGradientStart=\"lt\" linearGradientEnd=\"rb\" supportVisiableNotification=\"true\" supportGradientColors=\"true\" linearGradientColors=\"").append(colors).append("\" visibility=\"visiable\"/>\n  </GroupLayout>\n");
  return x.append(" </GroupLayout>\n").append(full?"</PortraitLayout>\n":"</GroupLayout>\n").toString();
 }
 private static void message(StringBuilder x,Options o,String common,String top,String bottom){
  if(o.message.isEmpty())return;
  x.append("  <AodTextView").append(common).append(" textSize=\"").append(o.messageSize).append("\" maxWidth=\"300\" text=\"").append(esc(o.message)).append("\" lineSpacing=\"1\" marginTop=\"").append(top).append("\" marginBottom=\"").append(bottom).append("\"/>\n");
 }
 private static void picture(StringBuilder x,Options o,String top,String bottom){
  if(o.picture.equals("none")||o.pictureW<=0||o.pictureH<=0||full(o))return;
  x.append("  <AodImageView width=\"").append(o.pictureW).append("\" height=\"").append(o.pictureH).append("\" imageName=\"picture.png\" marginTop=\"").append(top).append("\" marginBottom=\"").append(bottom).append("\"/>\n");
 }

 /**
  * Studio digits with a two-digit hour, checked on the RMX3521: TimeImageView loads prefix + digit + ".png" and follows the
  * phone's 12/24-hour setting, but in 12-hour time it hides the hour's tens digit when it is 0. So that slot is an overlay of a
  * fixed 0 under the tens digit; the tens images carry a black 0-shaped backing that covers the fixed 0 at 10-12 o'clock.
  * Sizes match NumberClockView: an image shows at DIGIT_SCALE of its pixel size, in dp.
  */
 private static void digits(StringBuilder x,Options o,String gravity){
  long w=Math.round(o.digitW*DIGIT_SCALE/PX_PER_DP*o.stretchX/100d),h=Math.round(o.digitH*DIGIT_SCALE/PX_PER_DP*o.stretchY/100d),cw=Math.round(o.colonW*DIGIT_SCALE/PX_PER_DP*o.stretchX/100d);
  String size=" width=\""+w+"\" height=\""+h+"\"",row="   <GroupLayout height=\"wrap_content\" width=\"wrap_content\" groupLayout=\"horizontal\" gravity=\""+gravity+"\">\n";
  String hours="    <GroupLayout height=\"wrap_content\" width=\"wrap_content\" groupLayout=\"overlay\">\n     <AodImageView"+size+" imageName=\""+PREFIX+"_0.png\"/>\n     <TimeImageView"+size+" numberDigits=\"hourTens\" numberImagePrefix=\""+TENS+"_\"/>\n    </GroupLayout>\n    <TimeImageView"+size+" numberDigits=\"hourOnes\" numberImagePrefix=\""+PREFIX+"_\"/>\n";
  String minutes="    <TimeImageView"+size+" numberDigits=\"minuteTens\" numberImagePrefix=\""+PREFIX+"_\"/>\n    <TimeImageView"+size+" numberDigits=\"minuteOnes\" numberImagePrefix=\""+PREFIX+"_\"/>\n";
  x.append("  <GroupLayout height=\"wrap_content\" width=\"wrap_content\" groupLayout=\"vertical\" gravity=\"").append(gravity).append("\">\n");
  if(o.stacked)x.append(row).append(hours).append("   </GroupLayout>\n").append(row).append(minutes).append("   </GroupLayout>\n");
  else x.append(row).append(hours).append("    <AodImageView width=\"").append(cw).append("\" height=\"").append(h).append("\" imageName=\"").append(PREFIX).append("_colon.png\"/>\n").append(minutes).append("   </GroupLayout>\n");
  x.append("  </GroupLayout>\n");
 }
 /** Names of the image files a layout needs, in a stable order. */
 public static List<String> images(Options in){
  Options o=in.fixed();List<String> names=new ArrayList<>();
  if(o.clock.equals("digits")){for(int d=0;d<10;d++)names.add(PREFIX+"_"+d+".png");names.add(PREFIX+"_colon.png");if(o.zeroHour)for(int d=0;d<3;d++)names.add(TENS+"_"+d+".png");}
  if(o.clock.equals("analog")){names.add("hand_hour.png");names.add("hand_minute.png");names.add("hand_center.png");if(!o.dial.equals("none"))names.add("dial.png");}
  if(full(o))names.add("canvas_aod.png");else if(!o.picture.equals("none")&&o.pictureW>0)names.add("picture.png");
  return names;
 }

 /**
  * layout.xml and every image, ready to zip. Runs on the phone (needs Android graphics and Studio's fonts).
  * @param pictureFile the chosen picture or depth subject, or null for none
  */
 /** Where the lock screen draws the depth subject and the clock (from the lock-screen design). */
 public static final class Lock {public int screenH=2400,subjScale=100,subjX=0,subjY=0,vpos=14;}
 public static Map<String,byte[]> render(Options in,File pictureFile,Lock lock)throws Exception{
  Options o=in.fixed();int ink=Color.parseColor(o.color),ink2=Color.parseColor(o.color2);Map<String,byte[]> images=new LinkedHashMap<>();
  if(o.picture.equals("subject")&&o.pictureFull){
   if(pictureFile==null||!pictureFile.isFile())throw new IOException("Separate a subject on the Wallpaper tab first, or choose another picture.");
   images.put("canvas_aod.png",png(portrait(pictureFile,lock,o.pictureLight)));
   // The lock-screen clock is centred at 12 % + vpos × 1.1 % of the height; put the AOD clock's top half a clock above that.
   double centre=lock.screenH*(.12+clamp(lock.vpos,-10,80)*.011)/PX_PER_DP,tall=(o.clock.equals("analog")?dialDp(o):o.size*(o.stacked?2:1))*o.stretchY/100d;
   o.clockTop=clamp((int)Math.round(centre-tall/2),0,700);
  }else if(!o.picture.equals("none")){
   if(pictureFile==null||!pictureFile.isFile())throw new IOException(o.picture.equals("subject")?"Separate a subject on the Wallpaper tab first, or choose another picture.":"Choose a picture first.");
   Bitmap p=picture(pictureFile,o);o.pictureW=(int)Math.round(p.getWidth()/PX_PER_DP);o.pictureH=(int)Math.round(p.getHeight()/PX_PER_DP);images.put("picture.png",png(p));
  }
  if(o.clock.equals("digits")){
   StudioTheme.Spec spec=new StudioTheme.Spec(new org.json.JSONObject().put("font",o.font).put("weight",o.weight).put("finish",o.finish).put("glow",o.glow).put("color",o.color).put("color2",o.color2));
   // Draw at the size the AOD will show, so digits stay sharp: cell height on screen = size dp.
   int h=(int)Math.ceil(o.size*PX_PER_DP/DIGIT_SCALE);double text=h/1.3;boolean halo=o.finish.contains("glow")||o.finish.equals("neon");
   float widest=0;for(int d=0;d<10;d++)widest=Math.max(widest,StudioTheme.measure(spec,""+d,text));
   int pad=(int)Math.ceil(text*(halo?.12:.04)),w=(int)Math.ceil(widest)+2*pad,cw=(int)Math.ceil(StudioTheme.measure(spec,":",text))+2*pad;
   for(int d=0;d<10;d++)images.put(PREFIX+"_"+d+".png",png(StudioTheme.glyph(spec,""+d,ink,ink2,text,w,h)));
   images.put(PREFIX+"_colon.png",png(StudioTheme.glyph(spec,":",ink,ink2,text,cw,h)));
   if(o.zeroHour){Bitmap zero=StudioTheme.glyph(spec,"0",ink,ink2,text,w,h),mask=blackShape(zero,Math.max(2,h/120));zero.recycle();
    for(int d=0;d<3;d++){Bitmap g=StudioTheme.glyph(spec,""+d,ink,ink2,text,w,h),out=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(out);c.drawBitmap(mask,0,0,null);c.drawBitmap(g,0,0,null);g.recycle();images.put(TENS+"_"+d+".png",png(out));}
    mask.recycle();o.digitW=w;o.digitH=h;o.colonW=cw;}
  }
  if(o.clock.equals("analog")){
   int px=(int)Math.round(dialDp(o)*PX_PER_DP);boolean halo=o.finish.contains("glow")||o.finish.equals("neon");float blur=halo?px*(.01f+.03f*o.glow/100f):0;
   images.put("hand_hour.png",png(hand(px,.27f,.036f,ink,blur)));
   images.put("hand_minute.png",png(hand(px,.41f,.024f,o.finish.equals("solid")?ink:ink2,blur)));
   Bitmap c=Bitmap.createBitmap(px,px,Bitmap.Config.ARGB_8888);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(ink2);new Canvas(c).drawCircle(px/2f,px/2f,px*.03f,p);p.setColor(0xff000000);new Canvas(c).drawCircle(px/2f,px/2f,px*.012f,p);images.put("hand_center.png",png(c));
   if(!o.dial.equals("none"))images.put("dial.png",png(dial(px,o.dial,ink,blur)));
  }
  Map<String,byte[]> files=new LinkedHashMap<>();files.put("layout.xml",layout(o).getBytes("UTF-8"));files.putAll(images);return files;
 }
 /** An opaque black copy of a glyph's shape, grown by r px so its glow is covered too. */
 static Bitmap blackShape(Bitmap glyph,int r){
  int w=glyph.getWidth(),h=glyph.getHeight();int[] a=new int[w*h],out=new int[w*h];glyph.getPixels(a,0,w,0,0,w,h);boolean[] on=new boolean[w*h];for(int i=0;i<a.length;i++)on[i]=(a[i]>>>24)>8;
  // Separable square dilation: rows, then columns.
  boolean[] row=new boolean[w*h];for(int y=0;y<h;y++)for(int x=0;x<w;x++){boolean v=false;for(int k=Math.max(0,x-r);k<=Math.min(w-1,x+r)&&!v;k++)v=on[y*w+k];row[y*w+x]=v;}
  for(int y=0;y<h;y++)for(int x=0;x<w;x++){boolean v=false;for(int k=Math.max(0,y-r);k<=Math.min(h-1,y+r)&&!v;k++)v=row[k*w+x];out[y*w+x]=v?0xff000000:0;}
  Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);b.setPixels(out,0,w,0,0,w,h);return b;
 }
 /** The depth subject on a full-screen canvas, placed and scaled exactly as StudioTheme places it on the lock screen (without parallax). */
 static Bitmap portrait(File file,Lock lock,int light)throws IOException{
  int H=Math.max(1600,Math.min(3200,lock.screenH));Bitmap b=ThemeBuilder.subject(file,H);double sc=clamp(lock.subjScale,50,200)/100d,sx=clamp(lock.subjX,-30,30)/100d,sy=clamp(lock.subjY,-30,30)/100d;
  Bitmap out=Bitmap.createBitmap(1080,H,Bitmap.Config.ARGB_8888);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);float k=clamp(light,15,100)/100f;ColorMatrix m=new ColorMatrix();m.setScale(k,k,k,1);p.setColorFilter(new ColorMatrixColorFilter(m));
  float x=(float)(1080*(.5+sx)-540*sc),y=(float)(H*(.5+sy)-H*sc/2);new Canvas(out).drawBitmap(b,null,new RectF(x,y,x+(float)(1080*sc),y+(float)(H*sc)),p);b.recycle();return out;
 }
 /** The picture scaled so its longer side is pictureSize dp, darkened to pictureLight % (less glare and burn-in on OLED). */
 private static Bitmap picture(File file,Options o)throws IOException{
  BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeFile(file.getPath(),bounds);if(bounds.outWidth<1||bounds.outHeight<1)throw new IOException("Unsupported picture");
  int target=(int)Math.round(o.pictureSize*PX_PER_DP),longest=Math.max(bounds.outWidth,bounds.outHeight);BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=Math.max(1,Integer.highestOneBit(Math.max(1,longest/(target*2))));
  Bitmap src=BitmapFactory.decodeFile(file.getPath(),opts);if(src==null)throw new IOException("Cannot decode the picture");
  // Trim fully transparent edges (depth subjects are full-screen layers), then scale.
  Rect r=opaque(src);float s=(float)target/Math.max(r.width(),r.height());int w=Math.max(1,Math.round(r.width()*s)),h=Math.max(1,Math.round(r.height()*s));
  Bitmap out=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);float k=o.pictureLight/100f;ColorMatrix m=new ColorMatrix();m.setScale(k,k,k,1);p.setColorFilter(new ColorMatrixColorFilter(m));
  new Canvas(out).drawBitmap(src,r,new Rect(0,0,w,h),p);src.recycle();return out;
 }
 private static Rect opaque(Bitmap b){
  int w=b.getWidth(),h=b.getHeight(),l=w,t=h,r=-1,bo=-1,step=Math.max(1,Math.max(w,h)/400);
  for(int y=0;y<h;y+=step)for(int x=0;x<w;x+=step)if(Color.alpha(b.getPixel(x,y))>16){if(x<l)l=x;if(x>r)r=x;if(y<t)t=y;if(y>bo)bo=y;}
  return r<0?new Rect(0,0,w,h):new Rect(Math.max(0,l-step),Math.max(0,t-step),Math.min(w,r+step+1),Math.min(h,bo+step+1));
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
