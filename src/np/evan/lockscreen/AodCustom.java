package np.evan.lockscreen;

import java.io.*;
import java.util.*;
import java.util.zip.*;

/**
 * Installs a Studio AOD layout through System UI's own import route, the one the realme AOD editor uses:
 * secure Setting_AodFileUris maps "aod/<user>/<id>/<file>" to a readable URI, Setting_AodClockModeFolder selects the
 * folder, and Setting_AodStyleEdited=1 asks System UI to copy the files. System UI resets the flag and reports
 * flag_copy_file_result (1 = copied). Checked on the RMX3521: System UI keeps only the newest imported folder, and a
 * missing folder falls back to the stock vertical clock. Restore writes back the two settings Studio changed.
 */
public final class AodCustom {
 public interface Waiter {void pause(long millis)throws Exception;}
 /** Whether the installed AOD app contains an asset (e.g. "assets/robotoregular.ttf"). */
 public interface Assets {boolean has(String path)throws Exception;}
 static final String FOLDER="Setting_AodClockModeFolder",URIS="Setting_AodFileUris",EDITED="Setting_AodStyleEdited",RESULT="flag_copy_file_result";
 static final int MAX_ENTRIES=40;static final long MAX_FILE=4L*1024*1024,MAX_TOTAL=16L*1024*1024,TIMEOUT=12000,STEP=250;
 private static final String MAGIC="EvanAodCustom1";
 private final AodLab.Phone phone;private final File backup,stage;private final Waiter waiter;private final Assets assets;
 private String note="Design an AOD clock, then apply it.";
 /** @param stage folder System UI can read (it holds MANAGE_EXTERNAL_STORAGE), one sub-folder per applied design. */
 public AodCustom(AodLab.Phone phone,File backup,File stage,Waiter waiter,Assets assets){this.phone=phone;this.backup=backup;this.stage=stage;this.waiter=waiter;this.assets=assets;}
 public static final class State {public boolean active,applied;public String folder,note;}
 public synchronized String note(){return note;}
 public synchronized boolean active(){return backup.isFile();}
 public synchronized State read()throws Exception{
  State s=new State();int user=phone.currentUser();s.active=backup.isFile();s.folder=phone.read(user,"secure",FOLDER);
  String id=ours(s.folder,user);s.applied=s.active&&id!=null&&new File(stage,id).isDirectory();s.note=note;return s;
 }
 /** The design id when a folder is one Studio imported for this user, otherwise null. */
 static String ours(String folder,int user){if(folder==null)return null;String prefix="aod/"+user+"/";if(!folder.startsWith(prefix))return null;String id=folder.substring(prefix.length());return id.matches("7[0-9]{12,15}")?id:null;}
 /** Ids start with 7 and are 13–16 digits, unlike the AOD app's millisecond timestamps (1…), so Studio never mistakes the AOD app's style for its own. */
 static String newId(long now){return "7"+String.format(Locale.US,"%015d",Math.abs(now)%1000000000000000L);}

 /** Validated entries: layout.xml plus [a-z0-9_].png images, within size limits. */
 static Map<String,byte[]> entries(File zip)throws IOException{
  Map<String,byte[]> out=new LinkedHashMap<>();long total=0;
  try(ZipInputStream in=new ZipInputStream(new FileInputStream(zip))){
   ZipEntry e;while((e=in.getNextEntry())!=null){
    String name=e.getName();if(e.isDirectory()||!(name.equals("layout.xml")||name.matches("[a-z0-9_]{1,40}\\.png")))throw new IOException("Unexpected file in the AOD design: "+name);
    if(out.containsKey(name))throw new IOException("Duplicate file in the AOD design: "+name);if(out.size()>=MAX_ENTRIES)throw new IOException("Too many files in the AOD design");
    ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){bytes.write(b,0,n);total+=n;if(bytes.size()>MAX_FILE||total>MAX_TOTAL)throw new IOException("The AOD design is too large");}
    out.put(name,bytes.toByteArray());
   }
  }
  byte[] layout=out.get("layout.xml");if(layout==null)throw new IOException("The AOD design has no layout");String xml=new String(layout,"UTF-8");
  if(layout.length>65536||!xml.startsWith("<?xml")||!xml.contains("<GroupLayout")||xml.contains("<!DOCTYPE")||xml.contains("<!ENTITY"))throw new IOException("The AOD layout is not a Studio layout");
  for(String name:out.keySet())if(name.endsWith(".png")){byte[] p=out.get(name);if(p.length<8||(p[0]&0xff)!=0x89||p[1]!='P'||p[2]!='N'||p[3]!='G')throw new IOException("Not a PNG image: "+name);}
  return out;
 }
 /** The JSON System UI reads. Names and paths are whitelisted above, so no escaping is needed. */
 static String uris(int user,String id,File dir,Collection<String> names){
  StringBuilder b=new StringBuilder("{");for(String n:names){if(b.length()>1)b.append(',');b.append('"').append("aod/").append(user).append('/').append(id).append('/').append(n).append("\":\"file://").append(new File(dir,n).getPath()).append('"');}
  return b.append('}').toString();
 }

 public synchronized String apply(File zip,long now)throws Exception{
  Map<String,byte[]> files=entries(zip);
  // A font the AOD app doesn't have could break AOD rendering, so every typefaceAsset must exist in the installed AOD app.
  for(String font:AodDesign.fonts(new String(files.get("layout.xml"),"UTF-8")))if(!font.matches("[A-Za-z0-9_.\\-]{1,60}\\.(ttf|otf)")||!assets.has("assets/"+font))throw new IOException("This phone's AOD app has no font "+font+". Choose another font.");
  int user=phone.currentUser();
  if("1".equals(phone.read(user,"secure","Setting_is_aod_light_os")))throw new IOException("Light OS AOD is selected; choose the full Always-On Display in Settings first.");
  Backup b=backup.isFile()?load():null;if(b!=null&&b.user!=user)throw new IOException("Restore the Studio AOD style in the original Android user first.");
  String beforeFolder=phone.read(user,"secure",FOLDER),beforeUris=phone.read(user,"secure",URIS);
  boolean created=b==null;if(created){b=new Backup();b.user=user;b.folder=beforeFolder;b.uris=beforeUris;save(b);}
  String id=newId(now);File dir=new File(stage,id);
  try{
   if(!dir.mkdirs()&&!dir.isDirectory())throw new IOException("Cannot create the AOD staging folder");
   for(Map.Entry<String,byte[]> e:files.entrySet())NativeThemeFiles.atomic(new File(dir,e.getKey()),e.getValue());
   String folder="aod/"+user+"/"+id;
   write(user,FOLDER,folder);write(user,URIS,uris(user,id,dir,files.keySet()));phone.write(user,"secure",EDITED,"1");
   String edited="1";for(long waited=0;waited<TIMEOUT&&"1".equals(edited);waited+=STEP){waiter.pause(STEP);edited=phone.read(user,"secure",EDITED);}
   if("1".equals(edited))throw new IOException("System UI did not pick up the AOD design within "+TIMEOUT/1000+" seconds.");
   String result=phone.read(user,"secure",RESULT);if(!"1".equals(result))throw new IOException("System UI could not copy the AOD design (result "+result+").");
  }catch(Exception e){
   String failure=e.getMessage();
   try{phone.write(user,"secure",EDITED,"0");writeBack(user,FOLDER,beforeFolder);writeBack(user,URIS,beforeUris);}catch(Exception undo){failure+="; restoring the previous style setting also failed: "+undo.getMessage()+". Tap Restore previous AOD style.";}
   delete(dir);if(created&&!failure.contains("Tap Restore"))backup.delete();note=failure+" Your previous AOD style setting is back.";throw new IOException(note,e);
  }
  // System UI has its own copy now. Keep only this design's staging folder.
  File[] old=stage.listFiles();if(old!=null)for(File f:old)if(!f.getName().equals(id)&&f.getName().matches("7[0-9]{12,15}"))delete(f);
  note="Your AOD clock is installed. The AOD redraws by itself; if Always-On Display is off, turn it on above.";return note;
 }
 public synchronized String restore()throws Exception{
  if(!backup.isFile()){note="No Studio AOD style to restore.";return note;}
  Backup b=load();int user=phone.currentUser();if(user!=b.user)throw new IOException("Restore the Studio AOD style in the original Android user.");
  String folder=phone.read(user,"secure",FOLDER);boolean external=folder!=null&&ours(folder,user)==null&&!Objects.equals(folder,b.folder);
  // If the AOD app or Settings chose another style since, leave that choice alone.
  if(!external){writeBack(user,FOLDER,b.folder);writeBack(user,URIS,b.uris);}
  File[] dirs=stage.listFiles();if(dirs!=null)for(File f:dirs)if(f.getName().matches("7[0-9]{12,15}"))delete(f);
  if(!backup.delete())throw new IOException("Settings restored; the AOD style backup could not be cleared.");
  note=external?"Studio's AOD backup is cleared. You picked another AOD style since, so it was left as it is."
   :"The AOD style setting from before Studio is back. If that was a custom style from the realme AOD app, the AOD shows the standard clock until you select it again in Settings → Always-On Display.";
  return note;
 }
 private void write(int user,String key,String value)throws Exception{phone.write(user,"secure",key,value);if(!Objects.equals(value,phone.read(user,"secure",key)))throw new IOException("AOD setting did not stick: "+key);}
 private void writeBack(int user,String key,String value)throws Exception{if(!Objects.equals(value,phone.read(user,"secure",key)))write(user,key,value);}
 static void delete(File f){if(f==null||!f.exists())return;File[] kids=f.isDirectory()&&!java.nio.file.Files.isSymbolicLink(f.toPath())?f.listFiles():null;if(kids!=null)for(File k:kids)delete(k);f.delete();}
 private static final class Backup {int user;String folder,uris;}
 private void save(Backup b)throws Exception{
  ByteArrayOutputStream bytes=new ByteArrayOutputStream();try(DataOutputStream out=new DataOutputStream(bytes)){out.writeUTF(MAGIC);out.writeInt(b.user);for(String v:new String[]{b.folder,b.uris}){out.writeBoolean(v!=null);if(v!=null){if(v.length()>16384)throw new IOException("AOD setting is too long to back up");out.writeUTF(v);}}}
  NativeThemeFiles.atomic(backup,bytes.toByteArray());
 }
 private Backup load()throws Exception{
  try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(NativeThemeFiles.read(backup)))){
   if(!MAGIC.equals(in.readUTF()))throw new IOException("Unrecognised AOD style backup; no settings were changed.");
   Backup b=new Backup();b.user=in.readInt();if(b.user<0||b.user>100000)throw new IOException("Invalid AOD style backup");
   String[] v=new String[2];for(int i=0;i<2;i++){v[i]=in.readBoolean()?in.readUTF():null;if(v[i]!=null&&v[i].length()>16384)throw new IOException("Invalid AOD style backup value");}
   if(in.read()!=-1)throw new IOException("Unexpected AOD style backup data");b.folder=v[0];b.uris=v[1];return b;
  }
 }
}
