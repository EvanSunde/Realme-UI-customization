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
  const saved={clock:'digits',font:'bebas',finish:'glow',align:'center',dial:'ticks',color:'#ffd3a5',color2:'#bba7ff',dateColor:'#ffffff',weight:400,size:90,top:20,glow:60,dateSize:16,stacked:false,date:true,battery:true,notifications:true,music:true};
  await page.evaluate(([font,saved])=>{receive('uiMetrics',{fontScale:font});receive('state',{design:{height:2400,v2:JSON.stringify({...DEFAULTS,font:'anton',weight:400,color:'#ff8c7a',finish:'neon',layout:'stacked',size:300,vpos:14,align:'left'})},aodDesign:saved,shadeChoices:SHADE_DEFAULTS,shadeDirty:false,shadePresets:[],presets:[],connected:true,busy:false,revision:0});},[font,saved]);
  await page.evaluate(()=>navigate('aoddesign'));
  assert(await page.evaluate(()=>actions.some(a=>a.action==='aodDesignRead')),'Opening the designer reads the install state');
  assert.equal(await page.evaluate(()=>aodd.font),'bebas','Saved design is loaded');
  assert(await page.locator('#aodPreview .aodp-t').isVisible(),'Preview shows the clock');
  assert(await page.locator('[data-act="aoddRestore"]').isDisabled(),'Restore waits for a Studio backup');
  // Switch to stacked analog and back; every change is saved as a draft.
  await page.locator('[data-aodx-set="stacked"][data-val="true"]').click();assert.equal(await page.evaluate(()=>aodd.stacked),true);
  await page.locator('[data-aodx-set="clock"][data-val="analog"]').click();assert(await page.locator('#aodPreview svg').isVisible(),'Analog preview');assert(await page.locator('[data-aodx="dial"]').isVisible(),'Dial choice for analog');
  await page.locator('[data-aodx-set="clock"][data-val="digits"]').click();
  await page.locator('[data-aodx="font"]').selectOption('orbitron');assert.equal(await page.evaluate(()=>aodd.weight),700,'Font change uses the font default weight');
  await page.locator('[data-aodx="finish"]').selectOption('gradient');assert(await page.locator('input[type=color][data-aodx="color2"]').count()===1,'Gradient shows a second colour');
  await page.locator('input[type=range][data-aodx="size"]').evaluate(e=>{e.value='120';e.dispatchEvent(new Event('input',{bubbles:true}));e.dispatchEvent(new Event('change',{bubbles:true}));});
  assert.equal(await page.evaluate(()=>aodd.size),120);
  await page.locator('input.txt[data-aodx="color"]').fill('#12ab34');await page.locator('input.txt[data-aodx="color"]').dispatchEvent('change');assert.equal(await page.evaluate(()=>aodd.color),'#12ab34');
  await page.locator('input.txt[data-aodx="color"]').fill('nope');await page.locator('input.txt[data-aodx="color"]').dispatchEvent('change');assert.equal(await page.evaluate(()=>aodd.color),'#ffffff','Invalid colours fall back');
  await page.locator('[data-aodx="music"]').uncheck();assert.equal(await page.evaluate(()=>aodd.music),false);
  await page.waitForFunction(()=>actions.some(a=>a.action==='aodDesignChange'&&a.payload.music===false));
  // Match the lock-screen clock.
  await page.locator('[data-act="aoddMatch"]').click();const m=await page.evaluate(()=>aodd);
  assert.equal(m.font,'anton');assert.equal(m.finish,'neon');assert.equal(m.color,'#ff8c7a');assert.equal(m.stacked,true);assert.equal(m.align,'left');assert.equal(m.size,130);assert(m.top>=0&&m.top<=75,'Match keeps the height in range');
  // Apply and restore go to the helper.
  await page.locator('[data-act="aoddApply"]').click();const a=await page.evaluate(()=>actions.filter(x=>x.action==='aodDesignApply').at(-1));assert.equal(a.payload.font,'anton','Apply sends the design');
  await page.evaluate(()=>receive('aodCustom',{error:false,note:'Installed',active:true,applied:true,folder:'aod/0/7001',aodOn:false}));
  assert(await page.locator('[data-act="aoddRestore"]').isEnabled(),'Restore available once installed');assert(await page.getByText('Installed on your AOD').isVisible());assert(await page.locator('.linkish[data-tab="aod"]').isVisible(),'AOD off points to the display switch');
  await page.locator('[data-act="aoddRestore"]').click();assert(await page.evaluate(()=>actions.some(x=>x.action==='aodDesignRestore')));
  await page.locator('[data-act="aoddReset"]').click();assert.equal(await page.evaluate(()=>aodd.font),'inter','Reset returns to defaults');
  for(const h of await page.locator('[data-aodx-set]').evaluateAll(es=>es.map(e=>e.getBoundingClientRect().height)))assert(h>=44,'Segment targets are touch-sized');
  assert(await page.evaluate(()=>document.documentElement.scrollWidth<=document.documentElement.clientWidth),width+' overflow');assert.deepEqual(errors,[]);console.log('AOD designer UI passed '+width+'x'+height+' font '+font);
 }
 await browser.close();server.close();console.log('AOD designer load, preview, clock types, fonts, finishes, colours, information toggles, lock-screen match, apply, restore and layout passed.');
})().catch(e=>{console.error(e);process.exit(1)});
