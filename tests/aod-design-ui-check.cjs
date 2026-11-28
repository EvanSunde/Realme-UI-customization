const fs=require('fs'),http=require('http'),path=require('path'),assert=require('assert');
const {chromium}=require((process.env.CODEX_PRIMARY_RUNTIME_NODE_MODULES?process.env.CODEX_PRIMARY_RUNTIME_NODE_MODULES+'/':'')+'playwright');
const ROOT=path.resolve(__dirname,'..'),ASSETS=path.join(ROOT,'assets');
(async()=>{
 const server=http.createServer((req,res)=>{const url=new URL(req.url,'http://localhost'),file=url.pathname.startsWith('/fonts/')?path.join(ASSETS,url.pathname):path.join(ASSETS,'studio.html');res.end(fs.readFileSync(file));});await new Promise(r=>server.listen(0,'127.0.0.1',r));
 const browser=await chromium.launch({executablePath:process.env.STUDIO_CHROME,headless:true,args:['--no-sandbox']});
 for(const [width,height,font]of [[320,568,1],[393,852,1],[360,640,2],[1024,768,1]]){
  const page=await (await browser.newContext({viewport:{width,height},isMobile:width<700,hasTouch:true})).newPage();const errors=[];page.on('pageerror',e=>errors.push(e.message));
  await page.addInitScript(()=>{window.actions=[];window.StudioNative={action:(a,raw)=>actions.push({action:a,payload:JSON.parse(raw)})};});
  await page.goto('http://127.0.0.1:'+server.address().port);
  // A saved design from 0.10.0 (with the old height setting) and a live wallpaper with teal and orange colours.
  const saved={clock:'system',font:'bebas',finish:'gradient',align:'center',dial:'ticks',color:'#ffd3a5',color2:'#bba7ff',dateColor:'#ffffff',weight:800,size:90,top:20,glow:60,dateSize:16,stacked:false,date:true,battery:true,notifications:true,music:true};
  await page.evaluate(([font,saved])=>{receive('uiMetrics',{fontScale:font});receive('state',{design:{height:2400,v2:JSON.stringify({...DEFAULTS,bg:'live',font:'anton',weight:400,color:'#ff8c7a',finish:'neon',layout:'stacked',size:300,align:'left'})},aodDesign:saved,wallColors:['#1f6f78','#f28c38','#202020'],shadeChoices:SHADE_DEFAULTS,shadeDirty:false,shadePresets:[],presets:[],connected:true,busy:false,revision:0});},[font,saved]);
  await page.evaluate(()=>navigate('aoddesign'));
  assert(await page.evaluate(()=>actions.some(a=>a.action==='aodDesignRead')),'Opening the designer reads the install state');
  const d0=await page.evaluate(()=>aodd);assert.equal(d0.top,undefined,'The old height setting is dropped');assert.equal(d0.autoColor,true,'Wallpaper colours are on by default');
  assert.notEqual(d0.color,'#ffd3a5','Clock colour follows the wallpaper');assert.notEqual(d0.dateColor,'#ffffff','Text colour follows the wallpaper too');
  const hue=await page.evaluate(c=>rgb2hsl(...hex2rgb(c))[0],d0.color);assert(hue>.4&&hue<.6,'The dominant colourful wallpaper hue (teal) leads: '+d0.color);
  await page.waitForFunction(()=>actions.some(a=>a.action==='aodDesignChange'&&a.payload.autoColor===true),null,{timeout:3000});
  assert(await page.locator('#aodPreview .aodp-t').isVisible(),'Preview shows the clock');
  assert(await page.locator('[data-act="aoddRestore"]').isDisabled(),'Restore waits for a Studio backup');
  // Rendered choices: weight, finish and text finish tiles.
  assert.equal(await page.locator('.aodd-tile[data-aodx-set="weight"]').count(),4,'Weight tiles');await page.locator('.aodd-tile[data-aodx-set="weight"][data-val="900"]').click();assert.equal(await page.evaluate(()=>aodd.weight),900);
  await page.locator('.aodd-tile[data-aodx-set="finish"][data-val="outline"]').click();assert.equal(await page.evaluate(()=>aodd.finish),'outline');
  await page.locator('.aodd-tile[data-aodx-set="textFinish"][data-val="gradient"]').click();assert.equal(await page.evaluate(()=>aodd.textFinish),'gradient');
  await page.locator('.aodd-tile[data-aodx-set="textWeight"][data-val="700"]').click();assert.equal(await page.evaluate(()=>aodd.textWeight),700);
  // Studio fonts as a swipeable row of rendered samples.
  await page.locator('.aodd-tile[data-aodx-set="clock"][data-val="digits"]').click();assert.equal(await page.evaluate(()=>aodd.finish),'outline','A finish both clock types have is kept');
  assert(await page.locator('.aodd-pick.scroll .aodd-tile[data-aodx-set="font"]').count()>=30,'Every Studio font is a rendered tile');
  await page.locator('.aodd-tile[data-aodx-set="font"][data-val="orbitron"]').scrollIntoViewIfNeeded();await page.locator('.aodd-tile[data-aodx-set="font"][data-val="orbitron"]').click();assert.equal(await page.evaluate(()=>aodd.weight),700,'Font change uses the font default weight');
  await page.locator('.aodd-tile[data-aodx-set="finish"][data-val="neon"]').scrollIntoViewIfNeeded();await page.locator('.aodd-tile[data-aodx-set="finish"][data-val="neon"]').click();assert(await page.locator('input[type=range][data-aodx="glow"]').count()===1,'Glow strength for neon');
  await page.locator('.aodd-tile[data-aodx-set="clock"][data-val="analog"]').click();assert(await page.locator('#aodPreview svg').isVisible(),'Analog preview');assert(await page.locator('[data-aodx="dial"]').isVisible(),'Dial choice for analog');
  await page.locator('.aodd-tile[data-aodx-set="clock"][data-val="system"]').click();assert.equal(await page.evaluate(()=>aodd.clock),'system');
  // Editing a colour turns wallpaper matching off; turning it back on recomputes.
  await page.locator('details[data-disclosure="aoddColors"] summary').click();
  await page.locator('input.txt[data-aodx="color"]').fill('#12ab34');await page.locator('input.txt[data-aodx="color"]').dispatchEvent('change');
  assert.deepEqual(await page.evaluate(()=>[aodd.color,aodd.autoColor]),['#12ab34',false],'Own colour turns matching off');
  await page.locator('[data-aodx="autoColor"]').check();assert.notEqual(await page.evaluate(()=>aodd.color),'#12ab34','Matching on recomputes colours');
  await page.locator('input[type=range][data-aodx="size"]').evaluate(e=>{e.value='120';e.dispatchEvent(new Event('input',{bubbles:true}));e.dispatchEvent(new Event('change',{bubbles:true}));});assert.equal(await page.evaluate(()=>aodd.size),120);
  await page.locator('[data-aodx="music"]').uncheck();assert.equal(await page.evaluate(()=>aodd.music),false);
  // Match the lock-screen clock: shape copies, colours stay on the wallpaper.
  const before=await page.evaluate(()=>aodd.color);await page.locator('[data-act="aoddMatch"]').click();const m=await page.evaluate(()=>aodd);
  assert.equal(m.stacked,true);assert.equal(m.align,'left');assert.equal(m.size,130);assert.equal(m.weight,400);assert.equal(m.color,before,'Wallpaper colours are kept');
  await page.locator('[data-act="aoddApply"]').click();const a=await page.evaluate(()=>actions.filter(x=>x.action==='aodDesignApply').at(-1));assert.equal(a.payload.stacked,true,'Apply sends the design');assert.equal(a.payload.textFinish,'gradient');
  await page.evaluate(()=>receive('aodCustom',{error:false,note:'Installed',active:true,applied:true,folder:'aod/0/7001',aodOn:false}));
  assert(await page.locator('[data-act="aoddRestore"]').isEnabled(),'Restore available once installed');assert(await page.getByText('Installed on your AOD').isVisible());assert(await page.locator('.linkish[data-tab="aod"]').isVisible(),'AOD off points to the display switch');
  await page.locator('[data-act="aoddRestore"]').click();assert(await page.evaluate(()=>actions.some(x=>x.action==='aodDesignRestore')));
  await page.locator('[data-act="aoddReset"]').click();assert.equal(await page.evaluate(()=>aodd.clock),'system','Reset returns to defaults');
  for(const h of await page.locator('[data-aodx-set]').evaluateAll(es=>es.map(e=>e.getBoundingClientRect().height)))assert(h>=44,'Choices are touch-sized');
  assert(await page.evaluate(()=>document.documentElement.scrollWidth<=document.documentElement.clientWidth),width+' overflow');assert(await page.locator('#panel').evaluate(el=>el.scrollWidth<=el.clientWidth+1),width+' panel overflow');assert.deepEqual(errors,[]);console.log('AOD designer UI passed '+width+'x'+height+' font '+font);
 }
 await browser.close();server.close();console.log('AOD designer load, wallpaper colours for clock and text, rendered weight/finish/font/text tiles, analog, own colours, lock-screen match, apply, restore and layout passed.');
})().catch(e=>{console.error(e);process.exit(1)});
