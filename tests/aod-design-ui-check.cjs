const fs=require('fs'),http=require('http'),path=require('path'),assert=require('assert');
const {chromium}=require((process.env.CODEX_PRIMARY_RUNTIME_NODE_MODULES?process.env.CODEX_PRIMARY_RUNTIME_NODE_MODULES+'/':'')+'playwright');
const ROOT=path.resolve(__dirname,'..'),ASSETS=path.join(ROOT,'assets');
(async()=>{
 const server=http.createServer((req,res)=>{const url=new URL(req.url,'http://localhost');if(url.pathname.startsWith('/aodfonts/')||url.pathname.startsWith('/preview/')){res.statusCode=404;res.end();return;}const file=url.pathname.startsWith('/fonts/')?path.join(ASSETS,url.pathname):path.join(ASSETS,'studio.html');res.end(fs.readFileSync(file));});await new Promise(r=>server.listen(0,'127.0.0.1',r));
 const browser=await chromium.launch({executablePath:process.env.STUDIO_CHROME,headless:true,args:['--no-sandbox']});
 for(const [width,height,font]of [[320,568,1],[393,852,1],[360,640,2],[1024,768,1]]){
  const page=await (await browser.newContext({viewport:{width,height},isMobile:width<700,hasTouch:true})).newPage();const errors=[];page.on('pageerror',e=>errors.push(e.message));
  await page.addInitScript(()=>{window.actions=[];window.StudioNative={action:(a,raw)=>actions.push({action:a,payload:JSON.parse(raw)})};});
  await page.goto('http://127.0.0.1:'+server.address().port);
  // A design saved by 0.10.0 (with its old height setting) and a live wallpaper with teal and orange.
  const saved={clock:'system',font:'bebas',finish:'gradient',align:'center',color:'#ffd3a5',color2:'#bba7ff',dateColor:'#ffffff',weight:800,size:90,top:20,date:true,battery:true,notifications:true,music:true};
  await page.evaluate(([font,saved])=>{receive('uiMetrics',{fontScale:font});receive('state',{design:{height:2400,v2:JSON.stringify({...DEFAULTS,bg:'live',font:'anton',weight:400,color:'#ff8c7a',finish:'neon',layout:'stacked',size:300,align:'left'})},aodDesign:saved,wallColors:['#1f6f78','#f28c38','#202020'],shadeChoices:SHADE_DEFAULTS,shadeDirty:false,shadePresets:[],presets:[],connected:true,busy:false,revision:0,subjectReady:true});},[font,saved]);
  // One AOD page under Tools; it reads music mode, then the display, then the custom clock.
  await page.evaluate(()=>navigate('aoddesign'));assert.equal(await page.evaluate(()=>UI.tab),'aod','The old designer link opens the AOD page');
  assert.equal(await page.evaluate(()=>actions.at(-1).action),'aodRead');
  await page.evaluate(()=>receive('aod',{active:false,enabled:false,styles:[],note:'ok',report:'r'}));await page.waitForFunction(()=>actions.some(a=>a.action==='aodDisplayRead'));
  await page.evaluate(()=>receive('aodDisplay',{on:false,mode:'saving',beginHour:6,beginMin:0,endHour:0,endMin:0,backup:false,note:''}));await page.waitForFunction(()=>actions.some(a=>a.action==='aodDesignRead'));
  assert(await page.getByText('AOD Off').isVisible(),'Status shows AOD off');
  const d0=await page.evaluate(()=>aodd);assert.equal(d0.top,undefined,'The old height setting is dropped');assert.equal(d0.autoColor,true);
  const hue=await page.evaluate(c=>rgb2hsl(...hex2rgb(c))[0],d0.color);assert(hue>.4&&hue<.6,'The dominant colourful wallpaper hue (teal) leads: '+d0.color);assert.notEqual(d0.dateColor,'#ffffff','Text colour follows the wallpaper too');
  assert(await page.locator('#aodPreview .aodp-t').isVisible(),'Preview shows the clock');assert(await page.locator('[data-act="aoddRestore"]').isDisabled(),'Restore waits for a Studio backup');
  assert.equal(await page.locator('.aodg [data-aodg]').count(),6,'Six groups');assert.equal(await page.locator('.aodg-body .aodd-tile[data-aodx-set="clock"]').count(),3,'Clock group first');
  // Clock: AOD fonts, weight, finish, stretch.
  assert.equal(await page.locator('.aodd-tile[data-aodx-set="typeface"]').count(),13,'Phone default plus the AOD app fonts');
  await page.locator('.aodd-tile[data-aodx-set="typeface"][data-val="robotobold.ttf"]').scrollIntoViewIfNeeded();await page.locator('.aodd-tile[data-aodx-set="typeface"][data-val="robotobold.ttf"]').click();assert.equal(await page.evaluate(()=>aodd.typeface),'robotobold.ttf');
  await page.locator('.aodd-tile[data-aodx-set="weight"][data-val="900"]').click();assert.equal(await page.evaluate(()=>aodd.weight),900);
  assert.equal(await page.evaluate(()=>aodd.zeroHour),true,'Two-digit hour by default');assert(/^\d\d$/.test(await page.evaluate(()=>aoddNow(aodd)[0])),'Preview pads the hour');
  await page.locator('[data-aodx-set="zeroHour"][data-val="false"]').click();assert.equal(await page.evaluate(()=>aodd.zeroHour),false);assert.equal(await page.evaluate(()=>aoddNow(aodd)[0]),String(new Date().getHours()%12||12),'Single-digit hour when chosen');
  await page.locator('[data-aodx-set="zeroHour"][data-val="true"]').click();assert.equal(await page.evaluate(()=>aodd.zeroHour),true);
  assert.equal(await page.evaluate(()=>aoddNow({...aodd,clock:'digits',hour24:true})[0]),String(new Date().getHours()).padStart(2,'0'),'Studio digits can show their own 24-hour time');assert.equal(await page.evaluate(()=>aoddNow({...aodd,clock:'digits',hour24:false})[0]),String(new Date().getHours()%12||12),'Phone setting: 12-hour without a zero');
  await page.evaluate(()=>{aodd={...aodd,clock:'digits'};renderPanel(true);});await page.locator('[data-aodx-set="hour24"][data-val="true"]').click();assert.equal(await page.evaluate(()=>aodd.hour24),true,'24-hour switch for Studio digits');assert.equal(await page.locator('[data-aodx-set="zeroHour"]').count(),0,'No 05 switch for Studio digits');
  await page.evaluate(()=>{aodd={...aodd,clock:'system',hour24:false};renderPanel(true);});
  await page.locator('.aodd-tile[data-aodx-set="finish"][data-val="outline"]').click();assert.equal(await page.evaluate(()=>aodd.finish),'outline');
  await page.locator('[data-disclosure="aoddShape"] summary').click();await page.locator('input[type=range][data-aodx="stretchY"]').evaluate(e=>{e.value='150';e.dispatchEvent(new Event('input',{bubbles:true}));e.dispatchEvent(new Event('change',{bubbles:true}));});assert.equal(await page.evaluate(()=>aodd.stretchY),150);
  await page.locator('.aodd-tile[data-aodx-set="clock"][data-val="digits"]').click();assert(await page.locator('.aodd-pick.scroll .aodd-tile[data-aodx-set="font"]').count()>=30,'Studio fonts as tiles');
  await page.locator('.aodd-tile[data-aodx-set="font"][data-val="orbitron"]').scrollIntoViewIfNeeded();await page.locator('.aodd-tile[data-aodx-set="font"][data-val="orbitron"]').click();assert.equal(await page.evaluate(()=>aodd.weight),700);
  await page.locator('.aodd-tile[data-aodx-set="clock"][data-val="analog"]').click();assert(await page.locator('#aodPreview svg').isVisible(),'Analog preview');
  await page.locator('.aodd-tile[data-aodx-set="clock"][data-val="system"]').click();
  // Colours.
  await page.locator('.aodg [data-aodg="colours"]').click();await page.locator('input.txt[data-aodx="color"]').fill('#12ab34');await page.locator('input.txt[data-aodx="color"]').dispatchEvent('change');
  assert.deepEqual(await page.evaluate(()=>[aodd.color,aodd.autoColor]),['#12ab34',false],'Own colour turns matching off');
  await page.locator('[data-aodx="autoColor"]').check();assert.notEqual(await page.evaluate(()=>aodd.color),'#12ab34','Matching on recomputes colours');
  // Info: date format, live lines, text style and font.
  await page.locator('.aodg [data-aodg="info"]').click();await page.locator('[data-aodx-set="dateFormat"][data-val="d/M"]').click();assert.equal(await page.evaluate(()=>aodd.dateFormat),'d/M');
  assert.equal(await page.locator('#aodPreview .aodp-i').first().textContent(),await page.evaluate(()=>{const d=new Date();return d.getDate()+'/'+(d.getMonth()+1)}),'Preview follows the date pattern');
  for(const k of ['uv','slices','cards'])await page.locator(`[data-aodx="${k}"]`).check();assert.deepEqual(await page.evaluate(()=>[aodd.uv,aodd.slices,aodd.cards]),[true,true,true]);
  await page.locator('[data-aodx="music"]').uncheck();await page.locator('.aodd-tile[data-aodx-set="textFinish"][data-val="gradient"]').click();await page.locator('.aodd-tile[data-aodx-set="textWeight"][data-val="700"]').click();
  assert.equal(await page.locator('.aodd-tile[data-aodx-set="textTypeface"]').count(),8,'Text fonts leave out digits-only fonts');
  await page.locator('.aodd-tile[data-aodx-set="textTypeface"][data-val="robotoregular.ttf"]').scrollIntoViewIfNeeded();await page.locator('.aodd-tile[data-aodx-set="textTypeface"][data-val="robotoregular.ttf"]').click();
  // Extras: own text and a picture.
  await page.locator('.aodg [data-aodg="extras"]').click();await page.locator('input[data-aodx="message"]').fill('If found, call <me>');await page.locator('input[data-aodx="message"]').dispatchEvent('change');
  assert.equal(await page.evaluate(()=>aodd.message),'If found, call <me>');assert.equal(await page.locator('#aodPreview .aodp-msg').textContent(),'If found, call <me>','Text is shown, not parsed');
  await page.locator('[data-aodx-set="picture"][data-val="image"]').click();await page.locator('[data-act="aoddPicture"]').click();assert(await page.evaluate(()=>actions.some(a=>a.action==='aodPicture')),'Choose picture');
  await page.locator('[data-aodx-set="picture"][data-val="subject"]').click();assert(await page.locator('input[type=range][data-aodx="pictureLight"]').count()===1,'Picture brightness');
  assert.equal(await page.evaluate(()=>aodd.pictureFull),true,'The subject sits where the lock screen shows it by default');assert.equal(await page.locator('input[type=range][data-aodx="pictureSize"]').count(),0,'No size: it matches the lock screen');
  await page.locator('[data-aodx-set="pictureFull"][data-val="false"]').click();assert.equal(await page.locator('input[type=range][data-aodx="pictureSize"]').count(),1,'Next to the clock has a size');await page.locator('[data-aodx-set="pictureFull"][data-val="true"]').click();
  await page.waitForFunction(()=>actions.some(a=>a.action==='aodDesignChange'&&a.payload.picture==='subject'&&a.payload.message==='If found, call <me>'),null,{timeout:3000});
  // When: the display controls live in their own group.
  await page.locator('.aodg [data-aodg="when"]').click();assert(await page.locator('[data-aodd="on"]').isVisible(),'Display switch');
  // Match, apply, restore.
  const before=await page.evaluate(()=>aodd.color);await page.locator('[data-act="aoddMatch"]').click();const m=await page.evaluate(()=>aodd);
  assert.equal(m.stacked,true);assert.equal(m.align,'left');assert.equal(m.size,130);assert.equal(m.weight,400);assert.equal(m.color,before,'Wallpaper colours are kept');
  await page.locator('[data-act="aoddApply"]').click();const a=await page.evaluate(()=>actions.filter(x=>x.action==='aodDesignApply').at(-1));assert.equal(a.payload.typeface,'robotobold.ttf');assert.equal(a.payload.dateFormat,'d/M');assert.equal(a.payload.uv,true);
  await page.evaluate(()=>receive('aodCustom',{error:false,note:'Installed',active:true,applied:true,folder:'aod/0/7001',aodOn:true}));
  assert(await page.locator('[data-act="aoddRestore"]').isEnabled(),'Restore once installed');assert(await page.locator('.aodd-status').getByText('Studio clock installed').isVisible());
  await page.locator('[data-act="aoddRestore"]').click();assert(await page.evaluate(()=>actions.some(x=>x.action==='aodDesignRestore')));
  for(const g of ['clock','colours','info','extras','when','more']){await page.locator(`.aodg [data-aodg="${g}"]`).click();assert(await page.locator('#panel').evaluate(el=>el.scrollWidth<=el.clientWidth+1),width+' panel overflow in '+g);
   for(const r of await page.locator('.aodg-body button:visible,.aodg button').evaluateAll(es=>es.map(e=>{const b=e.getBoundingClientRect();return [b.height,e.textContent.trim().slice(0,20)]})))assert(r[0]>=44,width+' touch target '+r[1]+' in '+g);}
  assert(await page.evaluate(()=>document.documentElement.scrollWidth<=document.documentElement.clientWidth),width+' overflow');assert.deepEqual(errors,[]);console.log('AOD page UI passed '+width+'x'+height+' font '+font);
 }
 await browser.close();server.close();console.log('AOD page: read chain, status, six groups, wallpaper colours, AOD fonts, weight/finish/stretch, Studio fonts, analog, date formats, UV/info row/cards, text style and font, own text, picture, display, match, apply, restore and layout passed.');
})().catch(e=>{console.error(e);process.exit(1)});
