// node test.cjs  (necesita playwright)
const {chromium}=require('playwright');
const CASES=[
['2 huevos y 80 g de avena','Huevo 100|Copos de avena 80'],
['dos huevos cincuenta gramos de avena y un plátano','Huevo 100|Copos de avena 50|Plátano 118'],
['pollo 150 gramos arroz 80 gramos','Pechuga de pollo a la plancha 150|Arroz blanco cocido 80'],
['pollo 150 gramos de arroz','Pechuga de pollo a la plancha 150|Arroz blanco cocido 150'],
['café con leche y 2 tostadas con una cucharada de aceite','Café con leche 200|Tostada de pan 60|Aceite de oliva 13.5'],
['ciento veinte gramos de salmón','Salmón cocinado 120'],
['treinta y cinco gramos de nueces','Nueces 35'],
['0,5 l de leche desnatada','Leche desnatada 500'],
['media docena de huevos','Huevo 300'],['un par de huevos','Huevo 100'],['medio aguacate','Aguacate 75'],
['arroz con leche','Arroz con leche 150'],['80 g de arroz integral en crudo','Arroz integral crudo 80'],
['una lata de atún','Atún en aceite escurrido 52'],['2 rebanadas de pan integral','Pan integral 64'],
['avena (40 g)','Copos de avena 40'],['un puñado de almendras','Almendras 30'],['1/2 manzana','Manzana 90'],
['desayuno: 1 kiwi\ncena: salmón 150 g con ensalada','Kiwi 70 @0|Salmón cocinado 150 @3|Lechuga 60 @3'],
['platno','Plátano 118'],['3 jamón serrano','?jamon serrano'],['una hamburguesa con queso y una coca cola zero','Hamburguesa con queso 119|Cola cero 330'],
['he comido un plato de lentejas con chorizo','Lentejas guisadas con chorizo 300'],['un vaso de leche','Leche semidesnatada 200'],['200 g de patatas fritas','Patatas fritas 200'],['uno y medio plátanos','Plátano 177'],['','']];
(async()=>{const b=await chromium.launch(),p=await b.newPage({viewport:{width:390,height:844}});let errs=[];p.on('pageerror',e=>errs.push(e.message));
await p.goto('file://'+__dirname+'/index.html',{waitUntil:'domcontentloaded'});let bad=0;
for(const[t,w]of CASES){const r=await p.evaluate(([t,m])=>parse(t,1).map(o=>o.bad?'?'+o.bad:o.f.n+' '+o.g+(m?' @'+o.meal:'')).join('|'),[t,w.includes('@')]);if(r!==w){bad++;console.log('MAL',JSON.stringify(t),'\n  sale  ',r,'\n  espera',w)}}
console.log(CASES.length-bad+'/'+CASES.length+' frases');
const ok=(n,c)=>{if(!c)bad++;console.log(c?'ok ':'MAL',n)};
ok('todos los nombres de Buscar se entienden',await p.evaluate(()=>FOODS.every(f=>{const r=parse(sayable(f.n),0);return r.length===1&&r[0].f===f})));
await p.click('nav [data-t=nota]');await p.fill('#txt','desayuno: 2 huevos, 80 g avena\ncomida: 150 g pollo, 180 g arroz, jamón serrano');
await p.fill('[data-g^="Copos"]','60');await p.press('[data-g^="Copos"]','Tab');
if(process.argv[2])await p.screenshot({path:process.argv[2]+'/1.png'});
const tirar=async(f)=>{const k=await p.locator('#add .kn').boundingBox(),w=(await p.locator('#add').boundingBox()).width-60,x=k.x+26,y=k.y+26;await p.mouse.move(x,y);await p.mouse.down();await p.mouse.move(x+w*f,y,{steps:20});if(process.argv[2]&&f<1)await p.screenshot({path:process.argv[2]+'/palanca.png'});await p.mouse.up();await p.waitForTimeout(400)};
await p.evaluate(()=>{window.H=[];window.tv=navigator.vibrate;Object.defineProperty(navigator,'vibrate',{value:x=>{H.push(x);return true}})});
await p.click('#add',{position:{x:200,y:30}});ok('un toque no guarda',await p.evaluate(()=>!items(day).length));
await tirar(.6);ok('soltar a medias no guarda',await p.evaluate(()=>!items(day).length&&H.filter(x=>x===7).length>=6));
await tirar(1.02);ok('hasta el tope vibra y guarda una vez',await p.evaluate(()=>H.filter(x=>x===38).length===1&&items(day).length===4));ok('guarda y deja lo no encontrado',await p.evaluate(()=>items(day).length===4&&items(day)[1].g===60&&$('txt').value==='jamon serrano'));
await p.click('[data-new]');await p.fill('#n-k','240');await p.fill('#n-p','30');await p.fill('#n-c','0.5');await p.fill('#n-f','13');await p.click('#n-ok');ok('alimento propio reconocido',await p.evaluate(()=>parsed()[0].f?.k===240));
await p.click('#v-nota [data-t=hoy]');await p.evaluate(()=>{OPEN=new Set([0,1,2,3]);draw();$('toast').hidden=true});await p.click('[data-rm]');ok('borra',await p.evaluate(()=>items(day).length===3));await p.click('#undo');ok('deshace',await p.evaluate(()=>items(day).length===4));
await p.reload({waitUntil:'domcontentloaded'});ok('persiste al recargar',await p.evaluate(()=>items(day).length===4&&CUSTOM.length===1));
await p.evaluate(()=>{OPEN=new Set([0,1,2,3]);draw()});await p.click('[data-fav]');ok('favorito',await p.evaluate(()=>prof().favs.length===1));
await p.click('[data-set]');await p.click('#s-ok');await p.evaluate(()=>{$('toast').hidden=true});await p.click('[data-plus="3"]');
await p.click('#quick [data-q="0"]');ok('favorito con un toque en Cena',await p.evaluate(()=>items(day).length===5&&items(day)[4].meal===3));
await p.evaluate(()=>{$('toast').hidden=true});await p.click(`[data-q="${await p.evaluate(()=>Q.length-1)}"]`);ok('comida guardada',await p.evaluate(()=>items(day).length===7));await p.click('#undo');
await p.click('#v-nota [data-t=hoy]');await p.evaluate(()=>{$('toast').hidden=true});await p.click('[data-agua="1"]');await p.click('[data-agua="1"]');await p.fill('#l-pasos','6200');await p.press('#l-pasos','Tab');await p.fill('#l-nota','Bien <b>');await p.press('#l-nota','Tab');
await p.fill('#l-sup','Creatina');await p.click('#supadd');await p.click('[data-sup="0"]');await p.click('[data-fav]');await p.click('[data-rm]');await p.click('#undo');
ok('agua, pasos, nota y suplementos no se pierden al editar comida',await p.evaluate(()=>{const x=dayDoc(day);return x.agua===500&&x.pasos===6200&&x.nota==='Bien <b>'&&x.supl[0]==='Creatina'&&x.items.length===5}));
await p.click('.days button:not([aria-current])');ok('otro día va aparte',await p.evaluate(()=>!dayDoc(day).agua&&!items(day).length));await p.evaluate(()=>{day=iso(new Date());for(let i=1;i<7;i++)setItems(shift(day,-i),[{id:'x'+i,n:'Ejemplo',g:100,meal:1,k:goal().k*(i===2?1.2:1),p:120,c:200,f:60,b:0,s:'USDA'}]);const k={};[74,73.4,73.1,72.2].forEach((v,i)=>k[shift(day,i*7-21)]=v);setProf({kgs:k,pmin:70,pmax:73});draw()});
await p.route('**/world.openfoodfacts.org/**',r=>r.fulfill({json:{products:[{product_name:'Barrita X',brands:'Y',nutriments:{'energy-kcal_100g':400,proteins_100g:20,carbohydrates_100g:40,fat_100g:15}}]},headers:{'access-control-allow-origin':'*'}}));
await p.click('nav [data-t=nota]');await p.fill('#txt','un plato de lentejas, dos huevos cocidos y un yogur');ok('pregunta qué yogur y no deja guardar',await p.evaluate(()=>$('add').disabled&&$('estado').textContent==='Falta elegir yogur'));
if(process.argv[2])await p.screenshot({path:process.argv[2]+'/1.png'});
await p.click('[data-f="Yogur griego"]');ok('al elegir se puede guardar',await p.evaluate(()=>!$('add').disabled&&parsed()[2].f.n==='Yogur griego'));
await p.fill('#txt','barrita rara');await p.click('[data-off]');await p.click('[data-i="0"]');ok('producto de marca (respuesta simulada)',await p.inputValue('#n-k')==='400');await p.click('#n-no');
ok('IA: solo acepta lo que está en la tabla',await p.evaluate(()=>{const r=readAI('<think>x</think>100 g de tomate triturado\n- 20 g de aceite de oliva\n30 g de unicornio\n99999 g de arroz\n1 huevo\nhola');return r.out.length===3&&r.lost.join()==='30 g de unicornio'}));
await p.evaluate(()=>{ai=async()=>({text:'150 g de tomate triturado\n10 g de aceite de oliva'});$('txt').value='salsa de la abuela';ov={};drawRes()});await p.click('[data-ai]');ok('IA: cambia el plato por ingredientes con datos USDA',await p.evaluate(()=>{const a=parsed();return a.length===2&&a.every(o=>!o.bad&&src(o.f)==='USDA')&&a[0].g===150}));await p.evaluate(()=>{ai=null});
{const c=await b.newContext({viewport:{width:390,height:844}}),q=await c.newPage();q.on('pageerror',e=>console.log('pageerror',e.message));await q.addInitScript(()=>{window.L=[];const ev=(t,d)=>setTimeout(()=>gramoEvento(t,d),20);window.Gramo={vibrar:(k,f)=>L.push(k),iaEstado:()=>ev('ia',{estado:'falta',pct:0,mb:2482,ram:8000}),iaDescargar:()=>ev('ia',{estado:'lista'}),iaPreguntar:(id,j)=>{const o=JSON.parse(j);L.push(o.plato);ev('respuesta',{id,texto:'50 g de pan\n30 g de jamón marciano'})},vozEmpezar:()=>{ev('voz',{tipo:'estado',on:true});ev('voz',{tipo:'parcial',texto:'dos huevos'});ev('voz',{tipo:'final',texto:'dos huevos'});ev('voz',{tipo:'estado',on:false})}}});
await q.goto(p.url());await q.waitForTimeout(150);await q.evaluate(()=>show('obj'));await q.click('#ia-d');await q.waitForTimeout(100);ok('móvil: la tarjeta de IA pasa a lista',await q.evaluate(()=>iaLista&&!!$('ia-x')));await q.evaluate(()=>show('nota'));await q.click('#mic');await q.waitForTimeout(200);ok('móvil: dictado llega a la lista',await q.evaluate(()=>/dos huevos/.test($('txt').value)&&parsed()[0].g===100));
await q.fill('#txt','bocata raro');await q.click('[data-ai]');await q.waitForTimeout(150);ok('móvil: la IA responde y lo que falta queda a la vista',await q.evaluate(()=>{const a=parsed();return L.includes('bocata raro')&&a.length===2&&!a[0].bad&&!!a[1].bad}));ok('móvil: atrás vuelve a Hoy y luego sale',await q.evaluate(()=>gramoAtras()&&!gramoAtras()));await c.close()}
for(const t of['menu','nota','evo','obj','hoy']){await p.evaluate(()=>{$('toast').hidden=true});await p.evaluate(t=>{if(t==='hoy')OPEN=new Set([0]);show(t)},t);ok(t+' sin desbordar',await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));if(process.argv[2])await p.screenshot({path:process.argv[2]+'/'+t+'.png',fullPage:true})}
ok('menú cerca del objetivo',await p.evaluate(()=>{for(let i=0;i<50;i++){newMenu();const k=menu.flat().reduce((t,x)=>t+nut(x.f,x.g).k,0);if(Math.abs(k/goal().k-1)>.1)return false}return true}));
ok('sin errores de página '+errs,!errs.length);await b.close();process.exit(bad?1:0)})();
