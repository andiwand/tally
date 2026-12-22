// Renders a camera scene of the design pages: node render.mjs <pay|link|med|shelf|parcel|wifi> <samples> <width> <folder>
// It writes a PNG and the corners of the codes. Needs Chrome with a GPU, and the network for three.js.
import http from 'node:http';import fs from 'node:fs';import os from 'node:os';import {spawn} from 'node:child_process';
const [,,name,n,w,outdir]=process.argv;const dir=new URL('.',import.meta.url).pathname;
const t0=Date.now();let ch;
const srv=http.createServer((q,r)=>{const b=[];q.on('data',d=>b.push(d));q.on('end',()=>{const body=Buffer.concat(b);
 if(q.url.startsWith('/scene')){r.setHeader('content-type','text/html');r.end(fs.readFileSync(dir+'scene.html'))}
 else if(q.url=='/log'){console.log(name,body.toString());r.end()}
 else if(q.url.startsWith('/done')){fs.writeFileSync(outdir+'/'+name+'.png',body);fs.writeFileSync(outdir+'/'+name+'.json',decodeURIComponent(q.url.split('q=')[1]));r.end();console.log(name,'done',(Date.now()-t0)/1000,'s');fin(0)}
 else{r.statusCode=404;r.end()}})});
const fin=c=>{ch?.kill();srv.close();setTimeout(()=>process.exit(c),200)};
srv.listen(0,'127.0.0.1',()=>{ch=spawn("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",['--headless=new','--enable-gpu','--use-angle=metal','--no-first-run','--user-data-dir='+os.tmpdir()+'/tally-render-'+name,'--window-size=900,1000','http://127.0.0.1:'+srv.address().port+'/scene?s='+name+'&n='+n+'&w='+w],{stdio:'ignore'})});
setTimeout(()=>{console.log(name,'timeout');fin(1)},+process.env.TMO||150000);
