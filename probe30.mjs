import {spawn} from "node:child_process";
import {readFileSync,mkdtempSync,existsSync,rmSync} from "node:fs";
import {tmpdir} from "node:os";
import {join} from "node:path";
const {user,admin,pw,uid,run,link,cid,item}={item:22,cid:62,link:"http://localhost:5173/items/task/22?commentId=62"};
const base="http://localhost:5173";
if(link!==base+"/items/task/"+item+"?commentId="+cid)process.exit(2);
const profile=mkdtempSync(join(tmpdir(),"cm-verify30-"));
const chrome=spawn("C:/Program Files/Google/Chrome/Application/chrome.exe",["--headless","--no-first-run","--disable-gpu","--disable-background-networking","--disable-extensions","--remote-debugging-port=0","--user-data-dir="+profile,"about:blank"],{stdio:"ignore"});
const sleep=ms=>new Promise(r=>setTimeout(r,ms)), log=(...x)=>console.log("UI",...x);
let sid,seq=0,ws,phase='start',hold,mode,paused;
const replies=new Map(), traffic=[];
function send(method,params={},sessionId=sid){return new Promise(resolve=>{replies.set(++seq,resolve);ws.send(JSON.stringify({method,params,id:seq,sessionId:sessionId||undefined}))})}
async function tab(){
 const target=await send("Target.createTarget",{url:"about:blank"},null);
 sid=(await send("Target.attachToTarget",{targetId:target.targetId,flatten:true},null)).sessionId;
 await send("Network.enable");await send("Page.enable");await send("Runtime.enable");await send("Emulation.setDeviceMetricsOverride",{width:1440,height:900,deviceScaleFactor:1,mobile:false});
 return sid;
}
const ev=async expression=>(await send("Runtime.evaluate",{expression,returnByValue:true})).result?.value;
async function until(exp,ms=7000){for(let i=0;i<ms/100;i++){if(await ev(exp))return true;await sleep(100)}return false}
const nav=async url=>{await send("Page.navigate",{url});await sleep(400)};
const text=q=>"document.body.innerText.includes("+JSON.stringify(q)+")";
const seen=selector=>'!!document.querySelector('+JSON.stringify(selector)+')';
const click=async t=>{let v=await ev("[...document.querySelectorAll('button,a')].find(b=>b.textContent.trim()==="+JSON.stringify(t)+")?.click()");await sleep(160)};
const key=async (k,code)=>{for(const type of ["keyDown","keyUp"])await send("Input.dispatchKeyEvent",{type,key:k,code:k,windowsVirtualKeyCode:code,nativeVirtualKeyCode:code})};
const insert=async text=>send('Input.insertText',{text});
async function signin(name){
 if(!await until(seen('input[type=password]')))throw Error('login missing');
 await ev("document.querySelector('input').focus()");await insert(name);await key("Tab",9);
 log("Tab to password, keyboard focus",await ev("document.activeElement.type==='password'"),await ev('document.activeElement.matches(":focus-visible")'));
 if(!await ev("document.activeElement.type==='password'"))await ev("document.querySelector('input[type=password]').focus()");
 if(!await ev("location.origin==='http://localhost:5173' && document.activeElement.type==='password'"))throw Error('input');
 await insert(pw);await key("Enter",13);
 await until("location.pathname!='/login'");await sleep(400);
}
const target='#comment-'+cid;
async function deep(){
 let found=await until(seen(target));await sleep(850);
 log("deep URL, title, expanded ancestors, highlight, in view",await ev("location.href==="+JSON.stringify(link)),await ev("document.querySelector('h1')?.textContent==="+JSON.stringify(run)),found?await ev('document.querySelectorAll("article:has('+target+') button[aria-expanded=true]").length'):0,await ev('getComputedStyle(document.querySelector("'+target+'").firstElementChild).backgroundColor'),await ev('(()=>{let r=document.querySelector("'+target+'").firstElementChild.getBoundingClientRect();return r.top>=60&&r.bottom<innerHeight-50})()'));
}
async function go(){
 for(let i=0;!existsSync(join(profile,"DevToolsActivePort"))&&i<80;i++)await sleep(100);
 const [port,path]=readFileSync(join(profile,"DevToolsActivePort"),"utf8").trim().split(/\r?\n/);
 ws=new WebSocket("ws://127.0.0.1:"+port+path);
 await new Promise(r=>ws.onopen=r);
 ws.onmessage=e=>{const m=JSON.parse(e.data),p=m.params;
 if(m.id){const r=replies.get(m.id);replies.delete(m.id);r?.(m.result||{});return}
 if(m.method==="Network.responseReceived" && p.response.status>=400)log("http",p.response.status,new URL(p.response.url).pathname.slice(-60));if(m.method==="Network.responseReceived"&&p.response.url.startsWith(base+'/api/'))traffic.push([m.sessionId,p.response.url.slice(base.length),p.response.status]);
 if(m.method==="Fetch.requestPaused"){
  const id=p.requestId;
  if(mode==='short'&&p.request.url===base+'/api/auth/login')send("Fetch.continueRequest",{requestId:id,url:'http://127.0.0.1:18030/api/auth/login'},m.sessionId);
  else if(mode==='post'&&p.request.method==='POST'||mode==='get'&&p.request.method==='GET')paused=id;
  else send("Fetch.continueRequest",{requestId:id},m.sessionId);
 }
 if(m.method==='Runtime.exceptionThrown')log('exception in',phase,p.exceptionDetails.lineNumber);
 };
 phase="login";
 const first=await tab(); await nav(link); await sleep(5500);
 log('location',await ev('[location.pathname,document.title,document.querySelector("vite-error-overlay")?.shadowRoot?.querySelector(".message")?.textContent.slice(0,140),document.querySelector("h1,h2")?.textContent.slice(0,80),document.body.innerText.length,document.querySelectorAll("input").length]'));
}
const timer=setTimeout(()=>{log("timeout",phase);chrome.kill();process.exit(1)},128000);
try{await go()}catch(e){log("stopped",phase,e.name)}finally{
clearTimeout(timer);if(ws?.readyState===1){ws.send(JSON.stringify({id:++seq,method:'Browser.close'}));await sleep(500);ws.close()}
chrome.kill();if(profile.startsWith(join(tmpdir(),'cm-verify30-')))try{rmSync(profile,{recursive:true,force:true,maxRetries:5})}catch{log('temporary browser profile cleanup failed')}
}

