package np.evan.lockscreen;
import java.util.*;
/** Only the resource controls exercised on the owner's firmware (realme 9, realme UI 5). */
public final class ShadeOptions {
 /** PANEL is behind the shade. TINT colours shade cards. BASE is the card fill under the tint, and the only card colour on the lock screen. */
 public static final String PANEL="notification_scrim_bg_mask_color",TINT="notification_material_background_color",BASE="notification_material_background_color_compass",BLUR="notification_material_blur_bg";
 /** Quick settings text: tile labels, their second line, the header clock and date, and large tiles off/on. Notification text is drawn by Android's templates, not these. */
 public static final String QS_LABEL="status_bar_qs_tile_label_color",QS_SUB="status_bar_qs_tile_second_label_color",QS_CLOCK="status_bar_qs_footer_clock",QS_DATE="status_bar_qs_footer_date",QS_TILE="status_bar_qs_highlight_tile_label_color",QS_TILE_ON="status_bar_qs_highlight_tile_label_color_active";
 public static final Set<String> KEYS=Collections.unmodifiableSet(new HashSet<>(Arrays.asList(PANEL,TINT,BASE,BLUR,QS_LABEL,QS_SUB,QS_CLOCK,QS_DATE,QS_TILE,QS_TILE_ON)));
 public boolean panelEnabled=true,cardsEnabled=true,changeBlur=false,textEnabled=false,tilesEnabled=false;
 public String panelColor="#80CBC4",cardColor="#B9F6CA",baseColor="#FAFAFA",blurColor="#00E676",textColor="#FFFFFF",tileColor="#000000",tileOnColor="#FFFFFF";
 public int panelAlpha=100,cardTintAlpha=25,cardOpacity=25,blurAlpha=25,blurMode=3;
 public void validate(){for(String c:new String[]{panelColor,cardColor,baseColor,blurColor,textColor,tileColor,tileOnColor})if(c==null||!c.matches("#[0-9a-fA-F]{6}"))throw new IllegalArgumentException("Choose a six-digit RGB colour");for(int a:new int[]{panelAlpha,cardTintAlpha,cardOpacity,blurAlpha})if(a<0||a>100)throw new IllegalArgumentException("Alpha must be between 0 and 100");if(blurMode < -1||blurMode>3)throw new IllegalArgumentException("Choose a supported blur mode");}
 public static String argb(String rgb,int percent){return String.format(Locale.US,"#%02X%s",Math.round(percent*255f/100f),rgb.substring(1).toUpperCase(Locale.US));}
 public Map<String,String> colors(){validate();Map<String,String> c=new LinkedHashMap<>();if(panelEnabled)c.put(PANEL,argb(panelColor,panelAlpha));if(cardsEnabled){c.put(TINT,argb(cardColor,cardTintAlpha));c.put(BASE,argb(baseColor,cardOpacity));c.put(BLUR,argb(blurColor,blurAlpha));}if(textEnabled)for(String k:new String[]{QS_LABEL,QS_SUB,QS_CLOCK,QS_DATE})c.put(k,argb(textColor,100));if(tilesEnabled){c.put(QS_TILE,argb(tileColor,100));c.put(QS_TILE_ON,argb(tileOnColor,100));}return c;}
 public ShadeOptions copy(){ShadeOptions o=new ShadeOptions();o.panelEnabled=panelEnabled;o.cardsEnabled=cardsEnabled;o.changeBlur=changeBlur;o.textEnabled=textEnabled;o.tilesEnabled=tilesEnabled;o.panelColor=panelColor;o.cardColor=cardColor;o.baseColor=baseColor;o.blurColor=blurColor;o.textColor=textColor;o.tileColor=tileColor;o.tileOnColor=tileOnColor;o.panelAlpha=panelAlpha;o.cardTintAlpha=cardTintAlpha;o.cardOpacity=cardOpacity;o.blurAlpha=blurAlpha;o.blurMode=blurMode;return o;}
 private static String hex(int rgb){return String.format(Locale.US,"#%06X",rgb&0xFFFFFF);}
 private static int rgb(String hex){return Integer.parseInt(hex.substring(1),16);}
 static String mix(String a,String b,double t){int x=rgb(a),y=rgb(b),out=0;for(int s=16;s>=0;s-=8){int p=(x>>s)&255,q=(y>>s)&255;out|=((int)Math.round(p+(q-p)*t))<<s;}return hex(out);}
 /**
  * A look from the wallpaper's colours, kept in step with wallLook() in studio.html.
  * The chosen colour fills the panel and the lock-screen cards; its partner tints the shade cards.
  * Intensity 60 reproduces the hand-made look this was tested with. Text and blur choices are kept.
  */
 public static ShadeOptions wallpaperLook(ShadeOptions template,int[] colors,int slot,int intensity){
  if(colors==null||colors.length==0)throw new IllegalArgumentException("No wallpaper colours");if(intensity<0||intensity>100)throw new IllegalArgumentException("Intensity must be between 0 and 100");
  int s=slot>=0&&slot<colors.length?slot:0,partner=colors.length<2?s:s==0?1:0;
  ShadeOptions o=template.copy();String main=hex(colors[s]),second=hex(colors[partner]);
  o.panelEnabled=true;o.cardsEnabled=true;o.changeBlur=false;
  o.panelColor=main;o.panelAlpha=intensity;
  o.cardColor=second;o.cardTintAlpha=(int)Math.round(intensity*5/6.0);
  o.baseColor=mix("#FAFAFA",main,.3);o.cardOpacity=(int)Math.round(intensity*.75);
  o.blurColor=main;o.blurAlpha=(int)Math.round(intensity*2/3.0);
  o.validate();return o;
 }
}
