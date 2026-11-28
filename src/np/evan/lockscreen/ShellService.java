package np.evan.lockscreen;
import android.os.Binder;
import android.os.Parcel;
import android.os.RemoteException;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.ZipFile;
/** Runs under Shizuku's shell identity. Accepts only this editor's exports. */
public final class ShellService extends Binder {
 public static final String DESCRIPTOR="np.evan.lockscreen.ThemeShell";
 private final EngineSelection selection=new EngineSelection(this::command);
 private final ShadeLab shade=new ShadeLab(new ShadeLab.Phone(){public String run(String... args)throws Exception{return command(args);}public void pause(long millis)throws Exception{Thread.sleep(millis);}public String themeStore()throws Exception{return ShellService.this.themeStore();}},new File("/data/theme"),new File("/data/local/tmp/evan-lockscreen-shade"),new File("/storage/emulated/0/Download/LockscreenStudio"));
 private final AodLab.Phone settings=new AodLab.Phone(){
  public int currentUser()throws Exception{return Integer.parseInt(command("/system/bin/am","get-current-user"));}
  public String read(int user,String space,String key)throws Exception{String value=command("/system/bin/settings","--user",Integer.toString(user),"get",space,key);return value.equals("null")?null:value;}
  public void write(int user,String space,String key,String value)throws Exception{if(value==null)command("/system/bin/settings","--user",Integer.toString(user),"delete",space,key);else command("/system/bin/settings","--user",Integer.toString(user),"put",space,key,value);}
  public boolean supports(String template)throws Exception{return nativeAodTemplates().contains(template);}
 };
 private final AodLab aod=new AodLab(settings,new File("/data/local/tmp/evan-lockscreen-aod/backup.bin"));
 private final AodDisplay display=new AodDisplay(settings,new File("/data/local/tmp/evan-lockscreen-aod/display.bin"));
 // System UI copies custom AOD files from here; it holds MANAGE_EXTERNAL_STORAGE, so a shell-written folder on shared storage is readable to it.
 private final AodCustom custom=new AodCustom(settings,new File("/data/local/tmp/evan-lockscreen-aod/custom.bin"),new File("/storage/emulated/0/Download/LockscreenStudio/.aod"),Thread::sleep,this::aodAsset);
 private final ApplyRecovery recovery=new ApplyRecovery();private String lastThemePath=null,awaitingPath=null;
 private final ShadeAuto auto=new ShadeAuto(shade,new File("/data/local/tmp/evan-lockscreen-shade/auto.json"),this::wallpaperColors);
 private volatile int active=0;private volatile long lastCall=0;
 public ShellService(){attachInterface(null,DESCRIPTOR);aod.recover();watchWallpaper();}
 /** Auto-match runs here because this helper keeps running after the app closes. It waits while the app is talking to the helper. */
 private void watchWallpaper(){Thread t=new Thread(()->{while(true){try{Thread.sleep(15000);if(active==0&&System.currentTimeMillis()-lastCall>20000&&!recovery.pending()&&auto.enabled())auto.tick();}catch(Throwable ignored){}}},"shade-auto");t.setDaemon(true);t.start();}
 /** The lock-screen wallpaper's colours (home screen if there is none), straight from the wallpaper service. */
 private int[] wallpaperColors()throws Exception{
  android.os.IBinder b=(android.os.IBinder)Class.forName("android.os.ServiceManager").getMethod("getService",String.class).invoke(null,"wallpaper");
  Object wm=Class.forName("android.app.IWallpaperManager$Stub").getMethod("asInterface",android.os.IBinder.class).invoke(null,b);
  java.lang.reflect.Method m=wm.getClass().getMethod("getWallpaperColors",int.class,int.class,int.class);
  android.app.WallpaperColors c=(android.app.WallpaperColors)m.invoke(wm,2,0,0);if(c==null)c=(android.app.WallpaperColors)m.invoke(wm,1,0,0);if(c==null)return null;
  List<Integer> out=new ArrayList<>();for(android.graphics.Color x:new android.graphics.Color[]{c.getPrimaryColor(),c.getSecondaryColor(),c.getTertiaryColor()})if(x!=null)out.add(x.toArgb());
  int[] a=new int[out.size()];for(int i=0;i<a.length;i++)a[i]=out.get(i);return a;
 }
 @Override protected boolean onTransact(int code,Parcel data,Parcel reply,int flags)throws RemoteException{
  if(code==INTERFACE_TRANSACTION){reply.writeString(DESCRIPTOR);return true;}
  if(code==16777115){System.exit(0);return true;}
  if(code<1||code>25)return super.onTransact(code,data,reply,flags);
  data.enforceInterface(DESCRIPTOR);String result;active++;
  try{
   if(code==25){result=shadeAction(code,data);}
   else if(code>=22){result=customAction(code,data);}
   else if(code>=19){result=displayAction(code,data);}
   else if(code>=15){result=shadeAction(code,data);}
   else if(code>=9){result=aodAction(code,data);}
   else if(code==1){String path=data.readString();boolean safe=data.readInt()!=0;if(recovery.pending())throw new IOException("Keep or revert the previous theme first");String previous=lastThemePath;result=apply(path,false);if(!result.contains("unavailable")){if(safe){awaitingPath=path;long until=recovery.arm(()->{if(previous!=null){try{String restored=apply(previous,false);if(restored.contains("unavailable"))throw new IOException("Rollback completion is unknown");lastThemePath=previous;}catch(Exception e){selection.restore();lastThemePath=null;}}else selection.restore();});result="CONFIRM:"+until+":Keep this lock screen? Otherwise the last Studio theme, or default keyguard, is restored.";}else lastThemePath=path;}}
   else if(code==5){if(recovery.pending())throw new IOException("Keep or revert the clock before applying icons");result=apply(data.readString(),true);}
   else if(code==6){if(recovery.keep()){lastThemePath=awaitingPath;result="Lock screen kept.";}else result="The confirmation period has ended. "+recovery.status();}
   else if(code==7){recovery.revert();result=recovery.status().equals("restored")?"Previous Studio theme, or the default lock screen, restored.":"RECOVERY:"+recovery.status();}
   else if(code==8){result="RECOVERY:"+recovery.status();}
   else if(code==2){if(recovery.pending())recovery.keep();selection.restore();result="Default lock screen selected. Turn the screen off and back on. Wallpaper is unchanged.";}
   else if(code==4){result=diagnostics();}
   else{selection.activate();result="Theme engine selected immediately. Turn the screen off and back on to check your clock.";}
  }catch(Exception e){result="ERROR: "+e.getMessage();}
  finally{active--;lastCall=System.currentTimeMillis();}
  reply.writeNoException();reply.writeString(result);return true;
 }
 private String shadeAction(int code,Parcel data)throws Exception{
  boolean error=false;String note=shade.note(),report="";
  try{if(code!=15&&recovery.pending())throw new IOException("Keep or revert the clock theme before changing the shade");if(code==16||code==17)auto.off();if(code==25)note=auto.set(new org.json.JSONObject(data.readString()));else if(code==16)note=shade.apply(ShadeJson.parse(new org.json.JSONObject(data.readString())));else if(code==17)note=shade.restore();else if(code==18){org.json.JSONObject j=new org.json.JSONObject(data.readString());note=j.has("windowBlur")?shade.windowBlur(j.getBoolean("windowBlur")):shade.blurOnly(j.getInt("blurMode"));}}
  catch(Exception e){error=true;note=e.getMessage();}
  ShadeLab.Readback r=null;try{r=shade.readback();report=r.text;}catch(Exception e){report="Readback unavailable: "+e.getMessage();if(!error){error=true;note=report;}}
  org.json.JSONObject colors=new org.json.JSONObject();String blur="";boolean night=false,windowBlur=true;if(r!=null){for(Map.Entry<String,String> c:r.colors.entrySet())colors.put(c.getKey(),c.getValue());blur=r.blur;night=r.night;windowBlur=r.windowBlur;}
  return "SHADE:"+new org.json.JSONObject().put("error",error).put("note",note).put("report",report).put("backup",shade.canRestore()).put("blur",blur).put("windowBlur",windowBlur).put("auto",auto.state()).put("night",night).put("colors",colors).toString();
 }
 /** Whether the installed AOD app contains an entry, read straight from its APK. */
 private boolean aodAsset(String entry)throws Exception{
  String paths=command("/system/bin/pm","path","--user",command("/system/bin/am","get-current-user"),"com.oplus.aod");
  for(String line:paths.split("\n"))if(line.startsWith("package:"))try(ZipFile apk=new ZipFile(line.substring(8).trim())){if(apk.getEntry(entry)!=null)return true;}
  return false;
 }
 private Set<String> aodTemplates;
 private synchronized Set<String> nativeAodTemplates()throws Exception{
  if(aodTemplates!=null)return aodTemplates;
  Set<String> found=new HashSet<>();String paths=command("/system/bin/pm","path","--user",command("/system/bin/am","get-current-user"),"com.oplus.aod");
  for(String line:paths.split("\n"))if(line.startsWith("package:"))try(ZipFile apk=new ZipFile(line.substring(8).trim())){
   for(String[] style:AodLab.STYLES){java.util.zip.ZipEntry entry=apk.getEntry("assets/"+style[2]);if(entry==null||entry.getSize()>65536)continue;
    try(InputStream in=apk.getInputStream(entry);ByteArrayOutputStream bytes=new ByteArrayOutputStream()){byte[] block=new byte[4096];int n;while((n=in.read(block))!=-1){bytes.write(block,0,n);if(bytes.size()>65536)throw new IOException("Unexpected native AOD asset size");}String xml=bytes.toString("UTF-8");if(xml.contains("<AodMediaView")&&xml.contains("supportVisiableMedia=\"true\""))found.add(style[2]);}
   }
  }
  aodTemplates=found;return found;
 }
 private String aodAction(int code,Parcel data)throws Exception{
  boolean error=false;String failure="";
  try{if(code==10||code==13){if(recovery.pending())throw new IOException("Keep or revert the lock-screen theme first");org.json.JSONObject request=new org.json.JSONObject(data.readString());if(custom.active()&&!"current".equals(request.optString("style","vertical")))throw new IOException("A Studio AOD clock is installed. Choose “Keep my current AOD style” to add song info to it, or restore the Studio AOD style first.");aod.start(request.optString("style","vertical"),code==13,request.optBoolean("smart",false));}else if(code==11)aod.restore();else if(code==14)aod.keep();aod.inspect();}
  catch(Exception e){error=true;failure=e.getMessage();}
  org.json.JSONArray styles=new org.json.JSONArray();String catalogError="";try{for(String[] s:AodLab.STYLES)if(aod.available(s[0]))styles.put(new org.json.JSONObject().put("id",s[0]).put("name",s[1]).put("tested",s[0].equals("vertical")));}catch(Exception e){catalogError="Built-in style scan unavailable. Keep current style is still available.";}
  boolean matches=false;try{matches=aod.matches();}catch(Exception e){error=true;failure="Could not check current AOD settings: "+e.getMessage();}
  return "AOD:"+new org.json.JSONObject().put("active",aod.pending()).put("enabled",aod.enabled()).put("matches",matches).put("style",aod.style()).put("smart",aod.smart()).put("styles",styles).put("catalogNote",catalogError).put("until",aod.until()).put("note",error?failure:aod.note()).put("report",aod.cachedReport()).put("error",error).toString();
 }
 private String customAction(int code,Parcel data)throws Exception{
  boolean error=false;String note=custom.note();
  try{
   if(code==23){
    String path=data.readString();if(recovery.pending())throw new IOException("Keep or revert the lock-screen theme first");
    if(aod.pending()&&!"current".equals(aod.style()))throw new IOException("Native AOD music mode selected a built-in style. Restore it on the Native AOD screen first, or enable it with “Keep my current AOD style”.");
    note=custom.apply(export(path,"Lockscreen-AOD-[0-9]+\\.zip"),System.currentTimeMillis());
   }else if(code==24)note=custom.restore();
  }catch(Exception e){error=true;note=e.getMessage();}
  org.json.JSONObject state=new org.json.JSONObject().put("error",error).put("note",note);
  try{AodCustom.State s=custom.read();int user=settings.currentUser();state.put("active",s.active).put("applied",s.applied).put("folder",s.folder==null?"":s.folder).put("aodOn","1".equals(settings.read(user,"secure","Setting_AodSwitchEnable")));}
  catch(Exception e){state.put("error",true).put("note",error?note:"Could not read AOD settings: "+e.getMessage());}
  return "AODCUSTOM:"+state;
 }
 /** A file this editor exported to Download/LockscreenStudio, by name pattern. */
 private static File export(String path,String pattern)throws IOException{
  if(path==null)throw new IOException("No exported file");File file=new File(path).getCanonicalFile();String root=new File("/storage/emulated/0/Download/LockscreenStudio").getCanonicalPath()+"/";
  if(!file.getPath().startsWith(root)||!file.getName().matches(pattern))throw new IOException("Only this editor's Downloads/LockscreenStudio exports are allowed");
  if(!file.isFile())throw new IOException("Export is missing: "+file);return file;
 }
 private String displayAction(int code,Parcel data)throws Exception{
  boolean error=false;String note=display.note();
  try{if(code==20){org.json.JSONObject j=new org.json.JSONObject(data.readString());note=display.apply(j.getBoolean("on"),j.getString("mode"),j.getInt("beginHour"),j.getInt("beginMin"),j.getInt("endHour"),j.getInt("endMin"));}else if(code==21)note=display.restore();}
  catch(Exception e){error=true;note=e.getMessage();}
  org.json.JSONObject state=new org.json.JSONObject().put("error",error).put("note",note);
  try{AodDisplay.State s=display.read();state.put("on",s.on).put("mode",s.mode).put("beginHour",s.beginHour).put("beginMin",s.beginMin).put("endHour",s.endHour).put("endMin",s.endMin).put("backup",s.backup).put("style",s.style==null?"":s.style);}
  catch(Exception e){state.put("error",true).put("note",error?note:"Could not read AOD settings: "+e.getMessage());}
  return "AODDISPLAY:"+state;
 }
 private String apply(String path,boolean iconsOnly)throws Exception{
  if(path==null)throw new IOException("No exported file");
  File file=new File(path).getCanonicalFile();
  String root=new File("/storage/emulated/0/Download/LockscreenStudio").getCanonicalPath()+"/";
  if(!file.getPath().startsWith(root)||!file.getName().matches((iconsOnly?"Lockscreen-Icons-":"Lockscreen-Studio-")+"[0-9]+\\.theme"))throw new IOException("Only this editor's Downloads/LockscreenStudio exports are allowed");
  if(!file.isFile())throw new IOException("Export is missing: "+file);
  try(ZipFile zip=new ZipFile(file)){
   if(zip.getEntry("themeInfo.xml")==null||zip.getEntry("wallpaper")==null||zip.getEntry(iconsOnly?"icons":"lock/lockstyle")==null)throw new IOException("Incomplete native theme package");
  }
  // A full native import clears unstaged modules. Preserve the existing shade,
  // clock (for icon-only applies), and other current native theme resources.
  NativeThemeFiles.preserveExport(file,new File("/data/theme"));
  if(!iconsOnly){
   String services=command("/system/bin/cmd","package","query-services","--components","-a","oplus.intent.action.keyguard","-p",EngineSelection.ENGINE);
   if(!services.contains("EngineKeyguardCtrl"))throw new IOException("The tested Realme lock-screen engine was not found");
   selection.probe();
  }
  // am returning means accepted, not applied. Wait for Theme Store's asynchronous callback.
  final String[] previousEngine=iconsOnly?shade.captureEngine():null;
  CompletableFuture<Boolean> completion=new CompletableFuture<>();Process logs=null;
  try{
   String since=new SimpleDateFormat("MM-dd HH:mm:ss.SSS",Locale.US).format(new Date());
   logs=new ProcessBuilder("/system/bin/logcat","-v","brief","-T",since,"ApplyColorTheme:I","*:S").redirectErrorStream(true).start();
   final Process stream=logs;
   Thread watcher=new Thread(()->{
    try(BufferedReader reader=new BufferedReader(new InputStreamReader(stream.getInputStream(),"UTF-8"))){
     String line;while((line=reader.readLine())!=null){
      if(line.contains("applyThemeByPathInThread, apply success!")){completion.complete(true);return;}
      if(line.contains("apply fail")||line.contains("applyColorThemeByPathInThread -- Throwable")){completion.complete(false);return;}
     }
    }catch(IOException ignored){}
   },"theme-completion");watcher.setDaemon(true);watcher.start();
   command("/system/bin/am","startservice","-n",themeStore()+"/com.nearme.themespace.services.ThemeApplyService","--es","THEME_PATH",file.getPath(),"--ez","IS_FROM_911","true");
   boolean applied;
   try{applied=completion.get(60,TimeUnit.SECONDS);}
   catch(TimeoutException e){
    // A timeout is not an apply acknowledgement. Do not select an incomplete clock theme.
    return "Theme Store's completion log was unavailable. Check the result on your phone; if the new clock was installed, tap Activate clock now. No automatic activation ran.";
   }
   if(!applied)throw new IOException("Theme Store reported an apply failure. No clock activation ran.");
   if(iconsOnly)return "Theme Store finished applying icons. Check the launcher; if the clock reverted to default, tap Activate clock now.";
   selection.activate();
   return "Theme Store finished; the custom clock was selected automatically. Turn the screen off and back on to check your design.";
  }finally{if(logs!=null)logs.destroy();if(previousEngine!=null)shade.restoreEngine(previousEngine);}
 }
 /** Realme/OPPO ship Theme Store as com.oplus.themestore; some regions and older builds use com.heytap.themestore. Same apply service in both. */
 public static final String[] THEME_STORES={"com.oplus.themestore","com.heytap.themestore"};
 private String themeStore;
 synchronized String themeStore()throws Exception{
  if(themeStore!=null)return themeStore;
  for(String pkg:THEME_STORES)if(command("/system/bin/pm","path",pkg).startsWith("package:"))return themeStore=pkg;
  throw new IOException("Theme Store was not found (looked for "+String.join(", ",THEME_STORES)+")");
 }
 private String diagnostics()throws Exception{
  StringBuilder out=new StringBuilder("Theme Store package: ");try{out.append(themeStore());}catch(Exception e){out.append(e.getMessage());}out.append("\nSelected lock-screen package: ").append(command("/system/bin/settings","get","system",EngineSelection.PKG_KEY)).append("\nSelected class: ").append(command("/system/bin/settings","get","system",EngineSelection.CLASS_KEY));
  out.append("\n\nKeyguard services:\n").append(command("/system/bin/cmd","package","query-services","--components","-a","oplus.intent.action.keyguard"));
  String packages=command("/system/bin/pm","list","packages");out.append("\n\nPossible AI / photo packages (not confirmed APIs):\n");int count=0;
  for(String line:packages.split("\n")){String lower=line.toLowerCase(Locale.US);if(lower.contains("gallery")||lower.contains("photos")||lower.contains("segment")||lower.contains("vision")||lower.contains("intelligence")||lower.contains(".ai")||lower.contains(".gms")||lower.contains("google.android.as")){out.append(line).append('\n');if(++count>=40)break;}}
  return out.toString();
 }
 private String command(String... args)throws Exception{
  Process p=new ProcessBuilder(args).redirectErrorStream(true).start();ByteArrayOutputStream output=new ByteArrayOutputStream();
  Thread reader=new Thread(()->{
   try(InputStream in=p.getInputStream()){
    byte[] b=new byte[2048];int n;while((n=in.read(b))!=-1)if(output.size()<32768)output.write(b,0,Math.min(n,32768-output.size()));
   }catch(IOException ignored){}
  });reader.setDaemon(true);reader.start();
  if(!p.waitFor(15,TimeUnit.SECONDS)){p.destroy();throw new IOException("Phone command timed out");}
  reader.join(2000);String text=output.toString("UTF-8").trim(),lower=text.toLowerCase(Locale.US);
  if(p.exitValue()!=0||lower.startsWith("error")||lower.startsWith("exception")||lower.startsWith("cmd: failure")||lower.contains("failure calling service")||lower.contains("\nerror:")||lower.contains("securityexception")||lower.contains("permission denial")||lower.contains("permission denied"))throw new IOException(text.isEmpty()?"Phone command failed":text);
  return text;
 }
}
