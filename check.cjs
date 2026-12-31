const fs=require('fs'),http=require('http')
const server=http.createServer((req,res)=>{
 if(req.url==='/report'){
   let body=''
   req.on('data',s=>body+=s)
   req.on('end',()=>{console.log(body);res.end('ok');server.close();setTimeout(()=>process.exit(),400)})
 }else if(req.url==='/') {
   res.setHeader('content-type','text/html; charset=utf-8')
   res.end('<div id="box"></div><pre id="report"></pre><script>'+fs.readFileSync('src/practice.js','utf8')+'\n'+fs.readFileSync('cases.js','utf8')+'\nfetch("/report",{method:"POST",body:report.textContent})</script>')
 }else res.end()
})
server.listen(0,'127.0.0.1',()=>{
 const proc=require('child_process').spawn("C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe",["--headless","--disable-gpu","--no-first-run","--user-data-dir="+process.cwd()+"/edgecases2","--dump-dom","http://127.0.0.1:"+server.address().port+"/"],{windowsHide:true})
 proc.on('exit',code=>console.log('exit',code))
 setTimeout(()=>{console.log('timeout');proc.kill();process.exit(1)},7000)
})
