import np.evan.lockscreen.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

public final class AodDesignCheck {
 static void check(boolean v,String message){if(!v)throw new AssertionError(message);}
 interface Task {void run()throws Exception;}
 static void fails(Task t,String message)throws Exception{boolean failed=false;try{t.run();}catch(Exception e){failed=true;}check(failed,message);}
 /** Pretends to be System UI: on Setting_AodStyleEdited=1 it "copies" (checks every URI points at an existing file) and reports the result. */
 static final class Phone implements AodLab.Phone {
  final Map<String,String> values=new HashMap<>();int user=0,writes=0;boolean ignoreImport=false,failCopy=false;String folderAtImport;
  public int currentUser(){return user;}
  public String read(int u,String space,String key){return values.get(u+"/"+space+"/"+key);}
  public void write(int u,String space,String key,String value){writes++;String k=u+"/"+space+"/"+key;if(value==null)values.remove(k);else values.put(k,value);
   if(key.equals("Setting_AodStyleEdited")&&"1".equals(value)&&!ignoreImport){folderAtImport=get("Setting_AodClockModeFolder");boolean ok=!failCopy;String uris=get("Setting_AodFileUris");
    for(String part:uris.substring(1,uris.length()-1).split(",")){String path=part.split("\":\"file://")[1];path=path.substring(0,path.length()-1);if(!new File(path).isFile())ok=false;}
    values.put(k,"0");values.put(u+"/secure/flag_copy_file_result",ok?"1":"0");}}
  public boolean supports(String template){return true;}
  String get(String key){return values.get(user+"/secure/"+key);}
  void put(String key,String value){values.put(user+"/secure/"+key,value);}
 }
 static File zip(File dir,String name,Map<String,byte[]> files)throws Exception{File f=new File(dir,name);try(ZipOutputStream z=new ZipOutputStream(new FileOutputStream(f))){for(Map.Entry<String,byte[]> e:files.entrySet()){z.putNextEntry(new ZipEntry(e.getKey()));z.write(e.getValue());z.closeEntry();}}return f;}
 static byte[] png(){return new byte[]{(byte)0x89,'P','N','G',13,10,26,10,0,0};}
 public static void main(String[] args)throws Exception{
  // Layout: pure XML for each clock type.
  AodDesign.Options o=new AodDesign.Options();String xml=AodDesign.layout(o);
  check(xml.contains("<TimeView")&&xml.contains("textWidget=\"800\"")&&xml.contains("linearGradientColors=\"#FFFFFF|#BBA7FF\"")&&AodDesign.images(o).isEmpty(),"Default: bold phone font with a gradient, no images");
  check(xml.contains("<GroupLayout gravity=\"center\"")&&!xml.contains("marginTop=\"240\""),"Centred: the AOD moves it for burn-in protection");
  o.textFinish="gradient";o.dateColor="#112233";o.dateColor2="#445566";o.textWeight=700;xml=AodDesign.layout(o);
  check(xml.contains("<DateView")&&xml.contains("linearGradientColors=\"#112233|#445566\"")&&xml.contains("textWidget=\"700\""),"Text gradient and weight");
  o.textFinish="outline";o.finish="outline";xml=AodDesign.layout(o);check(xml.contains("textStroke=\"true\"")&&!xml.contains("textStroke=\"false\""),"Outline clock and text");
  o=new AodDesign.Options();o.typeface="robotobold.ttf";o.textTypeface="nhg_text_45lt.ttf";o.stretchX=80;o.stretchY=150;o.spacing=10;o.dateFormat="EEEE, d MMMM";o.uv=true;o.slices=true;o.cards=true;o.message="Call <Evan> & \"go\"";o.messageTop=true;xml=AodDesign.layout(o);
  check(xml.contains("typefaceAsset=\"robotobold.ttf\"")&&xml.contains("typefaceAsset=\"nhg_text_45lt.ttf\"")&&AodDesign.fonts(xml).size()==2,"AOD-app fonts for clock and text");
  check(xml.contains("zoomX=\"0.80\" zoomY=\"1.50\"")&&xml.contains("letterSpacing=\"0.10\""),"Stretch and letter spacing");
  check(xml.contains("dateFormat=\"EEEE, d MMMM\"")&&xml.contains("<AodUvTextView")&&xml.contains("<OpSliceViewGroup")&&xml.contains("<AodSceneView"),"Date format and live lines");
  check(xml.contains("text=\"Call &lt;Evan&gt; &amp; &quot;go&quot;\"")&&xml.indexOf("<AodTextView")<xml.indexOf("<TimeView"),"Own text is escaped and can sit above the clock");
  o.textTypeface="OPlusSans2.0_ClockGX.ttf";o.typeface="../../evil.ttf";o.dateFormat="<x>";o.message="a\u0000b"+"x".repeat(100);AodDesign.Options g=o.fixed();
  check(g.textTypeface.isEmpty()&&g.typeface.isEmpty()&&g.dateFormat.isEmpty()&&g.message.length()==80&&!g.message.contains("\u0000"),"Digits-only fonts are not used for text; unknown fonts, bad patterns and control characters are dropped");
  o=new AodDesign.Options();o.picture="image";check(!AodDesign.layout(o).contains("picture.png"),"No picture without its size");o.pictureW=60;o.pictureH=40;o.pictureTop=false;xml=AodDesign.layout(o);
  check(xml.contains("imageName=\"picture.png\"")&&xml.contains("width=\"60\" height=\"40\"")&&xml.indexOf("picture.png")>xml.indexOf("<TimeView")&&AodDesign.images(o).contains("picture.png"),"Picture below the clock");
  o=new AodDesign.Options();o.picture="subject";check(!AodDesign.layout(o).contains("PortraitLayout"),"Full-screen subject waits for render to place the clock");
  o.clockTop=120;xml=AodDesign.layout(o);
  check(xml.contains("<PortraitLayout")&&xml.contains("supportSetLauncherWallpaper=\"false\" supportSetToLockWallpaper=\"false\"")&&xml.contains("imageName=\"canvas_aod.png\"")&&xml.contains("marginTop=\"120\"")&&xml.trim().endsWith("</PortraitLayout>"),"Subject full screen with the stock portrait structure, never touching wallpapers");
  check(xml.indexOf("<PortraitImageView")<xml.indexOf("<TimeView")&&!xml.contains("picture.png")&&AodDesign.images(o).contains("canvas_aod.png"),"Clock is drawn over the subject");
  o.pictureFull=false;o.pictureW=50;o.pictureH=80;xml=AodDesign.layout(o);check(!xml.contains("PortraitLayout")&&xml.contains("picture.png"),"Next to the clock keeps the centred layout");
  o=new AodDesign.Options();xml=AodDesign.layout(o);check(xml.contains("hourDigit=\"2\""),"Font clock shows a two-digit hour by default");o.zeroHour=false;check(!AodDesign.layout(o).contains("hourDigit"),"Single-digit hour when turned off");
  o=new AodDesign.Options();o.clock="digits";xml=AodDesign.layout(o);check(!xml.contains("hourDigit"),"Image digits have no hour-digit switch");
  check(xml.startsWith("<?xml")&&xml.contains("<NumberClockView")&&xml.contains("numberImagePrefix=\"sd\"")&&xml.contains("direction=\"horizontal\""),"Studio-font digits use the image clock");
  check(xml.contains("<DateView")&&xml.contains("<AodMediaView")&&xml.contains("<BatteryView")&&xml.contains("<NotificationView"),"Information views are included by default");
  List<String> names=AodDesign.images(o);check(names.size()==11&&names.contains("sd_0.png")&&names.contains("sd_9.png")&&names.contains("sd_colon.png"),"Digits 0-9 and a colon");
  { // Own 24-hour time for Studio digits: each digit image picked by a VariUI expression on #hour/#minute, sized like NumberClockView.
   AodDesign.Options z=new AodDesign.Options();z.clock="digits";z.digitW=298;z.digitH=424;z.colonW=189;
   check(AodDesign.layout(z).contains("<NumberClockView"),"Phone setting by default");z.hour24=true;String zx=AodDesign.layout(z);
   check(!zx.contains("<NumberClockView")&&!zx.contains("TimeImageView")&&!zx.contains("overlay\">\n     <AodImageView"),"No image clock or layered zero");
   for(String e:new String[]{"#hour/10","#hour%10","#minute/10","#minute%10"})check(zx.contains("imageName=\"'sd_'+int("+e+")+'.png'\""),"Digit expression "+e);
   check(zx.indexOf("#hour/10")<zx.indexOf("#hour%10")&&zx.indexOf("#hour%10")<zx.indexOf("sd_colon.png")&&zx.indexOf("sd_colon.png")<zx.indexOf("#minute/10"),"HH:MM order");
   check(zx.contains("width=\"77\" height=\"110\"")&&zx.contains("width=\"49\" height=\"110\" imageName=\"sd_colon.png\""),"Same on-screen size as NumberClockView");
   z.stacked=true;zx=AodDesign.layout(z);check(!zx.contains("sd_colon")&&zx.split("groupLayout=\"horizontal\"",-1).length==4,"Stacked: hours row over minutes row (plus the notification row)");
   z.stretchX=150;z.stacked=false;check(AodDesign.layout(z).contains("width=\"116\" height=\"110\""),"Stretch widens the digits");
   check(AodDesign.images(z).size()==11,"No extra images");z.digitW=0;check(AodDesign.layout(z).contains("<NumberClockView"),"Falls back to the image clock before render sizes the digits");
  }
  o.stacked=true;o.align="left";o.date=false;o.music=false;o.battery=false;o.notifications=false;xml=AodDesign.layout(o);
  check(xml.contains("direction=\"vertical\"")&&xml.contains("marginLeft=\"28\"")&&xml.contains("gravity=\"left\"")&&!xml.contains("<DateView")&&!xml.contains("<NotificationView"),"Stacked, left aligned, information off");
  o=new AodDesign.Options();o.clock="analog";o.size=200;xml=AodDesign.layout(o);
  check(xml.contains("<ImageClockView")&&xml.contains("hourHandName=\"hand_hour\"")&&xml.contains("imageName=\"dial.png\""),"Analog uses own hands and dial");
  check(xml.contains("height=\"300\""),"Dial size is clamped to the 360 dp screen");check(AodDesign.images(o).contains("dial.png")&&AodDesign.images(o).size()==4,"Analog images");
  o.dial="none";check(!AodDesign.layout(o).contains("dial.png")&&AodDesign.images(o).size()==3,"Hands only has no dial image");
  o=new AodDesign.Options();o.clock="system";o.finish="gradient";o.color="#ff0000";o.color2="#00ff00";o.weight=900;xml=AodDesign.layout(o);
  check(xml.contains("<TimeView")&&xml.contains("linearGradientColors=\"#FF0000|#00FF00\"")&&xml.contains("textWidget=\"900\"")&&AodDesign.images(o).isEmpty(),"Phone font uses TimeView with a gradient and weight");
  o=new AodDesign.Options();o.clock="evil";o.font="../x";o.finish="photo";o.textFinish="blink";o.align="up";o.color="red\" onload=\"x";o.size=9999;o.weight=5;o.textWeight=2000;AodDesign.Options f=o.fixed();
  check(f.clock.equals("system")&&f.font.equals("inter")&&f.finish.equals("solid")&&f.textFinish.equals("solid")&&f.align.equals("center")&&f.color.equals("#ffffff")&&f.size==AodDesign.MAX_SIZE&&f.weight==100&&f.textWeight==900,"Unknown and out-of-range values fall back");
  check(!AodDesign.layout(o).contains("onload"),"Colours cannot inject attributes");

  // Import: backup, readback, System UI handshake, rollback and restore.
  File dir=Files.createTempDirectory("aod-design-").toFile(),stage=new File(dir,"stage"),backup=new File(dir,"custom.bin");
  try{
   Phone p=new Phone();String original="aod/0/1678329336342",originalUris="{\"aod\\/0\\/1678329336342\\/layout.xml\":\"content:\\/\\/com.oplus.aod\\/aod_file\\/0\\/1678329336342\\/layout.xml\"}";
   p.put("Setting_AodClockModeFolder",original);p.put("Setting_AodFileUris",originalUris);p.put("flag_copy_file_result","1");
   AodCustom c=new AodCustom(p,backup,stage,ms->{},path->path.equals("assets/robotoregular.ttf"));check(!c.read().active&&!c.read().applied,"Nothing installed at first");
   AodDesign.Options digits=new AodDesign.Options();digits.clock="digits";Map<String,byte[]> files=new LinkedHashMap<>();files.put("layout.xml",AodDesign.layout(digits).getBytes("UTF-8"));for(String n:AodDesign.images(digits))files.put(n,png());
   File good=zip(dir,"Lockscreen-AOD-1.zip",files);
   c.apply(good,1795836000000L);String folder=p.get("Setting_AodClockModeFolder");
   check(folder.startsWith("aod/0/7")&&folder.equals(p.folderAtImport),"Folder selected before the import trigger");check(c.read().active&&c.read().applied&&backup.isFile(),"Installed with a backup");
   String uris=p.get("Setting_AodFileUris");check(uris.contains("\"aod/0/"+folder.substring(6)+"/layout.xml\":\"file://")&&uris.contains("sd_colon.png"),"Every file is mapped");
   check("0".equals(p.get("Setting_AodStyleEdited")),"System UI acknowledged the import");
   File[] staged=stage.listFiles();check(staged.length==1&&new File(staged[0],"layout.xml").isFile()&&new File(staged[0],"sd_7.png").isFile(),"Files staged for System UI");
   c.apply(good,1795836009999L);check(stage.listFiles().length==1&&!p.get("Setting_AodClockModeFolder").equals(folder),"A new apply keeps only the newest staging folder");
   String installed=p.get("Setting_AodClockModeFolder");p.failCopy=true;fails(()->c.apply(good,1795836019999L),"A failed copy is reported");p.failCopy=false;
   check(installed.equals(p.get("Setting_AodClockModeFolder"))&&stage.listFiles().length==1,"A failed copy rolls back to the previous folder");
   p.ignoreImport=true;fails(()->c.apply(good,1795836029999L),"A missing acknowledgement times out");p.ignoreImport=false;
   check(installed.equals(p.get("Setting_AodClockModeFolder"))&&"0".equals(p.get("Setting_AodStyleEdited")),"Timeout clears the trigger and rolls back");
   for(String[] bad:new String[][]{{"../evil.png","x"},{"layout.xml","not xml"},{"notes.txt","x"},{"shell.png","notpng"}}){
    Map<String,byte[]> m=new LinkedHashMap<>(files);if(bad[0].equals("layout.xml"))m.put("layout.xml",bad[1].getBytes("UTF-8"));else m.put(bad[0],bad[1].getBytes("UTF-8"));
    File z=zip(dir,"Lockscreen-AOD-9.zip",m);int writes=p.writes;fails(()->c.apply(z,1795836039999L),"Rejects "+bad[0]);check(p.writes==writes,"A rejected design never writes settings");
   }
   Map<String,byte[]> doctype=new LinkedHashMap<>(files);doctype.put("layout.xml","<?xml version='1.0'?><!DOCTYPE x [<!ENTITY e SYSTEM 'file:///etc/passwd'>]><GroupLayout/>".getBytes("UTF-8"));File dz=zip(dir,"Lockscreen-AOD-8.zip",doctype);fails(()->c.apply(dz,1L),"Rejects DTDs");
   Map<String,byte[]> fontFiles=new LinkedHashMap<>(files);AodDesign.Options withFont=new AodDesign.Options();withFont.typeface="robotobold.ttf";fontFiles.put("layout.xml",AodDesign.layout(withFont).getBytes("UTF-8"));File fz=zip(dir,"Lockscreen-AOD-7.zip",fontFiles);
   int before=p.writes;fails(()->c.apply(fz,7L),"A font the AOD app doesn't have is rejected");check(p.writes==before,"A missing font never writes settings");
   withFont.typeface="robotoregular.ttf";fontFiles.put("layout.xml",AodDesign.layout(withFont).getBytes("UTF-8"));File fy=zip(dir,"Lockscreen-AOD-6.zip",fontFiles);c.apply(fy,8L);check(p.get("Setting_AodClockModeFolder").startsWith("aod/0/7"),"A font the AOD app has is accepted");
   p.user=10;fails(()->c.apply(good,2L),"Other user is rejected while a backup exists");fails(c::restore,"Restore only in the original user");p.user=0;
   c.restore();check(original.equals(p.get("Setting_AodClockModeFolder"))&&originalUris.equals(p.get("Setting_AodFileUris"))&&!backup.exists()&&stage.listFiles().length==0,"Restore writes back both settings and clears staging");
   check(c.restore().contains("No Studio"),"Second restore is a no-op");
   c.apply(good,3L);p.put("Setting_AodClockModeFolder","aod/aod_layout_particle.xml");c.restore();check("aod/aod_layout_particle.xml".equals(p.get("Setting_AodClockModeFolder"))&&!backup.exists(),"A style chosen elsewhere since is left alone");
   Phone fresh=new Phone();AodCustom first=new AodCustom(fresh,new File(dir,"first.bin"),new File(dir,"stage2"),ms->{},path->path.equals("assets/robotoregular.ttf"));fresh.failCopy=true;fails(()->first.apply(good,4L),"First apply can fail");check(!new File(dir,"first.bin").exists()&&fresh.get("Setting_AodClockModeFolder")==null,"A failed first apply leaves no backup and no setting");
   fresh.failCopy=false;fresh.put("Setting_is_aod_light_os","1");int writes=fresh.writes;fails(()->first.apply(good,5L),"Light OS is rejected");check(fresh.writes==writes,"Light OS never writes");
   Files.write(new File(dir,"bad.bin").toPath(),"junk".getBytes("UTF-8"));AodCustom bad=new AodCustom(p,new File(dir,"bad.bin"),stage,ms->{},path->path.equals("assets/robotoregular.ttf"));fails(bad::restore,"Unreadable backup is not trusted");fails(()->bad.apply(good,6L),"Unreadable backup blocks new changes");
   System.out.println("Validated custom AOD: AOD-app fonts (checked against the AOD app), stretch, spacing, date formats, UV/info row/smart cards, escaped own text, picture, centred phone-font default, text gradient/weight/outline, digit, phone-font and analog layouts, value clamping, file whitelist, System UI import handshake, rollback on copy failure and timeout, staging cleanup, user isolation, Light OS guard, exact restore and leaving later choices alone.");
  }finally{AodCustomCleanup.delete(dir);}
 }
 static final class AodCustomCleanup {static void delete(File f){File[] k=f.listFiles();if(k!=null)for(File x:k)delete(x);f.delete();}}
}
