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
  o=new AodDesign.Options();o.clock="digits";xml=AodDesign.layout(o);
  check(xml.startsWith("<?xml")&&xml.contains("<NumberClockView")&&xml.contains("numberImagePrefix=\"sd\"")&&xml.contains("direction=\"horizontal\""),"Studio-font digits use the image clock");
  check(xml.contains("<DateView")&&xml.contains("<AodMediaView")&&xml.contains("<BatteryView")&&xml.contains("<NotificationView"),"Information views are included by default");
  List<String> names=AodDesign.images(o);check(names.size()==11&&names.contains("sd_0.png")&&names.contains("sd_9.png")&&names.contains("sd_colon.png"),"Digits 0-9 and a colon");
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
   AodCustom c=new AodCustom(p,backup,stage,ms->{});check(!c.read().active&&!c.read().applied,"Nothing installed at first");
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
   p.user=10;fails(()->c.apply(good,2L),"Other user is rejected while a backup exists");fails(c::restore,"Restore only in the original user");p.user=0;
   c.restore();check(original.equals(p.get("Setting_AodClockModeFolder"))&&originalUris.equals(p.get("Setting_AodFileUris"))&&!backup.exists()&&stage.listFiles().length==0,"Restore writes back both settings and clears staging");
   check(c.restore().contains("No Studio"),"Second restore is a no-op");
   c.apply(good,3L);p.put("Setting_AodClockModeFolder","aod/aod_layout_particle.xml");c.restore();check("aod/aod_layout_particle.xml".equals(p.get("Setting_AodClockModeFolder"))&&!backup.exists(),"A style chosen elsewhere since is left alone");
   Phone fresh=new Phone();AodCustom first=new AodCustom(fresh,new File(dir,"first.bin"),new File(dir,"stage2"),ms->{});fresh.failCopy=true;fails(()->first.apply(good,4L),"First apply can fail");check(!new File(dir,"first.bin").exists()&&fresh.get("Setting_AodClockModeFolder")==null,"A failed first apply leaves no backup and no setting");
   fresh.failCopy=false;fresh.put("Setting_is_aod_light_os","1");int writes=fresh.writes;fails(()->first.apply(good,5L),"Light OS is rejected");check(fresh.writes==writes,"Light OS never writes");
   Files.write(new File(dir,"bad.bin").toPath(),"junk".getBytes("UTF-8"));AodCustom bad=new AodCustom(p,new File(dir,"bad.bin"),stage,ms->{});fails(bad::restore,"Unreadable backup is not trusted");fails(()->bad.apply(good,6L),"Unreadable backup blocks new changes");
   System.out.println("Validated custom AOD: centred phone-font default, text gradient/weight/outline, digit, phone-font and analog layouts, value clamping, file whitelist, System UI import handshake, rollback on copy failure and timeout, staging cleanup, user isolation, Light OS guard, exact restore and leaving later choices alone.");
  }finally{AodCustomCleanup.delete(dir);}
 }
 static final class AodCustomCleanup {static void delete(File f){File[] k=f.listFiles();if(k!=null)for(File x:k)delete(x);f.delete();}}
}
