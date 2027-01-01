const box=document.getElementById('box')
const report=document.getElementById('report')
function assert(b,msg){if(!b)throw new Error(msg)}
function setup(kind,html) {
    box.innerHTML='<form id="submitTest"><div>1. '+kind+'题</div><p>示例题目</p>'+html+'</form>'
    let info=practice(null,null)
    assert(info.kind===kind,JSON.stringify(info))
    return info
}
try {
for (const [kind,n,answers] of [['单选',2,['B']],['单选',3,['C']],['单选',4,['D']],['单选',6,['F']],['多选',5,['B','E']],['判断',2,['A']]]) {
    let items=''
    for(let i=0;i<n;i++)items+='<li onclick="this.classList.toggle(\'cur\')"><em>'+String.fromCharCode(65+i)+'</em><p>选项'+i+'</p></li>'
    items=items.replaceAll("<li ","<li class=answer-item ");
    let info=setup(kind,'<ul class="answerList">'+items+'</ul>')
    assert(info.count===n,'count')
    assert(practice(info.key,['Z']).error,'range')
    assert(practice(info.key,['A','A']).error,'duplicate')
    assert(practice(info.key,answers).message.startsWith('已填写'),'write')
    assert(practice(info.key,answers).error,'repeat')
    report.textContent+=kind+n+' OK '
}
for(const [kind,html,answers] of [['填空','<input type=text><textarea></textarea>',['一','二']],['简答','<div style="white-space:pre-wrap" contenteditable=true></div>',['一行文本\n第二行']],['简答','<textarea></textarea>',['测试']]]) {
    const info=setup(kind,html)
    assert(practice(info.key,[]).error,'empty')
    assert(practice(info.key,['1','2','3']).error,'count')
    assert(practice(info.key,answers).message.startsWith('已填写'),'fields')
    assert(practice(null,null).filled,'filled')
    report.textContent+=kind+answers.length+' OK '
}
let info=setup('填空','<input type=text>')
box.querySelector('p').textContent='已翻页'
assert(practice(info.key,['1']).error,'change')
box.innerHTML='<div class="answer-item">判断题<label class="option-item"><input type=radio name=t>错</label><label class="option-item"><input type=radio name=t>对</label></div>'
info=practice(null,null)
assert(practice(info.key,['B']).message.startsWith('已填写'),'bool')
box.innerHTML='<div id=submitTest>单选题</div><div class=answer-item>多选题</div>'
assert(practice(null,null).error,'multi')
box.innerHTML='<form id="submitTest">简答题<div id="ananas-editor-answer"><iframe id="ueditor_0"></iframe></div></form>'
const editor=box.querySelector('iframe').contentDocument.body
editor.contentEditable='true'
editor.innerHTML='<p><br></p>'
const rich=practice(null,null)
assert(rich.count===1 && !rich.filled,'empty editor')
assert(practice(rich.key,['测试文字\n只作验证']).message.startsWith('已填写'),'rich editor')
assert(practice(rich.key,['覆盖']).error && editor.innerText.includes('测试文字'),'preserve')
editor.innerHTML='<img alt="文件">'
assert(practice(null,null).filled,'preserve attachment')
assert(practice(practice(null,null).key,['文字']).error && editor.querySelector('img'),'attachment guard')
editor.innerText='旧答案'
assert(practice(practice(null,null).key,['新答案']).message.startsWith('已填写') && editor.innerText==='新答案','rich overwrite')
for(const kind of ['单选','判断']){
    info=setup(kind,'<label class=option-item><input type=radio name=q checked>A</label><label class=option-item><input type=radio name=q>B</label>')
    assert(practice(info.key,['A']).message.startsWith('答案一致'),'same')
    assert(practice(info.key,['B']).message.startsWith('已填写') && !box.querySelector('input').checked,kind)
}
info=setup('多选',['A','B','C'].map(x=>'<label class=option-item><input type=checkbox '+(x==='C'?'':'checked')+'>'+x+'</label>').join(''))
assert(practice(info.key,['B','C']).message.startsWith('已填写'),'multi replace')
assert(practice(practice(null,null).key,['C','B']).message.startsWith('答案一致'),'multi same')
info=setup('填空','<input type=text value=a><input type=text value=b>')
const fields=box.querySelectorAll('input')
let writes=0
fields[0].oninput=()=>writes++
assert(practice(info.key,['a','?']).error && fields[1].value==='b','invalid')
assert(practice(info.key,['a','c']).message.startsWith('已填写') && writes===0,'partial')
info=practice(null,null)
fields[1].value='手动'
assert(practice(info.key,['a','d']).error && fields[1].value==='手动','manual')
report.textContent+='overwrite OK '
info=setup('单选','<ul class="answerList"><li><input type="radio" name="q">甲</li><li><input type="radio" name="q">乙</li></ul>')
assert(practice(info.key,['B']).message.startsWith('已填写') && box.querySelectorAll('input')[1].checked,'nested radio')
info=setup('判断','<ul class="answerList"><li><em>对</em></li><li><em>错</em></li></ul>')
let presses=0
const marker=box.querySelector('em')
marker.onclick=()=>presses++
assert(practice(info.key,['A']).verifyLater && presses===1,'nested click')
marker.classList.add('cur')
assert(practice(info.key,['A'],false,true).message.startsWith('已填写') && presses===1,'verify once')
report.textContent+='nested OK '
const radio='<div class="singleChoice answerList radioList"><span class="No">序号</span><div class="answerInfo"><cc>测试</cc></div></div>'
info=setup('单选',radio+radio)
const touch=practice(info.key,['B'])
const rows=box.querySelectorAll('.radioList')
assert(touch.touch && rows[1].contains(document.elementFromPoint(touch.x*innerWidth,touch.y*innerHeight)),'radio target')
assert(!practice(info.key,['B'],false,true).touch,'no second tap')
rows[1].style.pointerEvents='none'
assert(practice(info.key,['B']).error,'covered')
report.textContent+='radio target OK '
const multi=radio.replace('singleChoice','multipleChoice').replace('radioList','checkList')
info=setup('多选',multi.repeat(4))
const checks=box.querySelectorAll('.checkList')
checks[1].classList.add('cur')
info=practice(null,null)
let expected=info.key
for(const i of [0,3,1]){
    const action=practice(expected,['A','D'])
    assert(action.touch && checks[i].contains(document.elementFromPoint(action.x*innerWidth,action.y*innerHeight)),'multi position')
    assert(practice(action.nextKey,['A','D']).error,'no double tap')
    checks[i].classList.toggle('cur')
    expected=action.nextKey
}
assert(practice(expected,['A','D']).message.startsWith('答案一致'),'multi final')
checks[2].classList.add('cur')
assert(practice(expected,['A','D']).error,'multi manual change')
info=setup('多选','<ul class="answerList"><li><input type="checkbox">甲</li><li><input type="checkbox">乙</li></ul>')
assert(practice(info.key,['A','B']).message.startsWith('已填写'),'nested checks')
info=setup('多选',multi.replace('multipleChoice answerList checkList','customRow').repeat(5))
assert(info.count===5 && practice(info.key,['B','C']).touch,'unknown rows')
assert(practice()===true,'precheck custom rows')
box.innerHTML='<form id="submitTest">普通页面</form>'
assert(practice()!==true,'precheck non-question')
info=setup('多选','<ul class="answerList">'+'<li><label role="checkbox"><input type="checkbox">选项</label></li>'.repeat(3)+'</ul>')
assert(practice(info.key,['A','C']).message.startsWith('已填写'),'wrapped checkbox')
info=setup('多选','<ul class="answerList"><li><input type=checkbox>甲</li><li><input type=checkbox><input type=checkbox>乙</li></ul>')
assert(practice(info.key,['A','B']).error && !box.querySelector('input').checked,'two distinct checkboxes')
info=setup('多选',multi+multi.replace('class="multipleChoice','style="height:130vh" class="multipleChoice')+multi)
const longRows=box.querySelectorAll('.checkList')
const firstTap=practice(info.key,['A','C'])
for(let time=0;time<4;time++){
    const waiting=practice(firstTap.nextKey,['A','C'],false,false,firstTap.pendingIndex)
    assert(waiting.waiting && !waiting.touch,'delayed update never retaps')
}
longRows[1].classList.add('cur')
assert(practice(firstTap.nextKey,['A','C'],false,false,firstTap.pendingIndex).error,'user edit while waiting')
longRows[1].classList.remove('cur')
longRows[0].classList.add('cur')
const scrolled=practice(firstTap.nextKey,['A','C'],false,false,firstTap.pendingIndex)
assert(scrolled.scrolled && !scrolled.touch,'offscreen scroll first')
const finalTap=practice(scrolled.nextKey,['A','C'])
assert(finalTap.touch && longRows[2].contains(document.elementFromPoint(finalTap.x*innerWidth,finalTap.y*innerHeight)),'remeasure after scroll')
longRows[2].classList.add('cur')
assert(practice(finalTap.nextKey,['A','C'],false,false,finalTap.pendingIndex).message.startsWith('答案一致'),'offscreen confirmed')
window.scrollTo(0,0)
report.textContent+='multi touch OK precheck OK wrapped OK delayed OK scroll OK '
const yooc=Function('location','return ('+practice.toString()+')')({origin:'https://exam.yooc.me',pathname:'/group/practice'})
box.innerHTML='<header>在线考试<button>交卷</button></header><div><div>单选题</div><div>1、[1分] 示例</div><ul><li>A.短选项</li><li>B.长选项</li><li>C.其他</li></ul></div><ul><li>上一题</li><li>考试倒计时</li><li>下一题</li></ul>'
const options=box.querySelectorAll('div li')
for(const item of options)item.onclick=()=>item.classList.add('selected')
const first=yooc(null,null,true)
assert(first.kind==='单选' && first.count===3 && first.options[1]==='B：长选项','yooc read')
options[0].style.height='120px'
assert(yooc(first.key,['B'],true).message.startsWith('已填写') && options[1].classList.contains('selected'),'yooc position')
options[1].classList.remove('selected')
let clicks=0
options[1].onclick=()=>clicks++
assert(yooc(first.key,['B'],true).verifyLater,'deferred')
options[1].classList.add('option-checked')
assert(yooc(first.key,['B'],true,true).message.startsWith('已填写') && clicks===1,'read only')
const second=yooc(null,null,true)
options[0].parentNode.append(options[0])
assert(yooc(second.key,['A'],true).error,'yooc reorder')
assert(practice(null,null).error,'scope')
report.textContent+='yooc OK '
const campus=Function('location','return ('+practice.toString()+')')({
    origin:'http://127.0.0.1:8290',pathname:'/app/explorationmobile/',hash:'#discussion'
})
box.innerHTML='<header>Discussion</header><p>Choose one picture.</p><img width="160" height="60"><div>上传我的作品</div><input type="file"><textarea maxlength="500" placeholder="输入文字作答或进行备注..."></textarea><button>提 交</button>'
const draft=box.querySelector('textarea')
const discussion=campus(null,null,'ucampus')
assert(campus(undefined,null,'ucampus')===true && discussion.image && discussion.count===1,'discussion read')
assert(!discussion.text.includes('上传我的作品'),'discussion trim')
let sent=false
box.querySelector('button').onclick=()=>sent=true
assert(campus(discussion.key,['a'.repeat(501)],'ucampus').error,'discussion limit')
draft.value='my edit'
assert(campus(discussion.key,['test'],'ucampus').error && draft.value==='my edit','discussion changed')
draft.value=''
assert(campus(discussion.key,['test'],'ucampus').verifyLater && draft.value==='test','discussion write')
assert(campus(discussion.key,['test'],'ucampus',true).message.startsWith('已填写') && !sent,'discussion verify')
box.querySelector('p').textContent='Next topic'
assert(campus(discussion.key,['test'],'ucampus',true).error,'discussion navigation')
report.textContent+='U Campus OK '
box.innerHTML='<header>Before you listen</header><img width="180" height="82"><div>1/2</div><p>1. What river is depicted?</p><textarea placeholder="请输入答案..."></textarea><aside style="position:absolute;left:140vw;top:10px">2. Another question<textarea></textarea></aside>'
const river=campus(null,null,'ucampus')
assert(river.image && river.text.includes('What river') && !river.text.includes('Another'),'listening read')
box.querySelector('div').textContent='2/2'
assert(campus(river.key,['sample'],'ucampus').error,'listening switched')
box.querySelector('div').textContent='1/2'
assert(campus(river.key,['sample'],'ucampus').verifyLater && campus(river.key,['sample'],'ucampus',true).message.startsWith('已填写'),'listening verify')
assert(box.querySelector('aside textarea').value==='','listening offscreen')
report.textContent+='Before listening OK '
box.querySelector('header').textContent='A different lesson'
box.querySelector('img').src='/scene.jpg'
const shared=campus(null,null,'ucampus')
box.querySelector('div').textContent='2/2'
const following=campus(null,null,'ucampus')
assert(shared.group && shared.group===following.group && following.number===2,'shared material')
box.querySelector('img').src='/different.jpg'
assert(campus(null,null,'ucampus').group!==shared.group,'changed material')
box.innerHTML='<p>Choose the answer.</p><label><input type="radio" name="r">Yes</label><label><input type="radio" name="r">No</label>'
const radioQ=campus(null,null,'ucampus')
assert(radioQ.kind==='单选' && campus(radioQ.key,['B'],'ucampus').message.startsWith('已填写'),'campus radio')
box.innerHTML='<p>Select all that apply.</p><label><input type="checkbox">North</label><label><input type="checkbox">South</label>'
const multiQ=campus(null,null,'ucampus')
assert(multiQ.kind==='多选' && campus(multiQ.key,['A','B'],'ucampus').message.startsWith('已填写'),'campus multiple')
box.innerHTML='<p>Complete the sentence: <input> and <input> today.</p>'
const blanks=campus(null,null,'ucampus')
assert(blanks.kind==='填空' && blanks.count===2 && blanks.text.includes('today'),'campus blanks')
assert(campus(blanks.key,['a','b'],'ucampus').verifyLater && campus(blanks.key,['a','b'],'ucampus',true).message.startsWith('已填写'),'campus blanks verify')
box.innerHTML='<p>1/2</p><textarea placeholder="写评论"></textarea>'
assert(campus(null,null,'ucampus').error,'reject comment')
box.innerHTML='<h3>Notes</h3>'+Array.from({length:7},(_,i)=>'<p>part '+(i+1)+') <input> end</p>').join('')
box.lastElementChild.style.marginTop='110vh'
const notes=campus(null,null,'ucampus')
const player=document.createElement('div')
player.className='audio-material-wrapper'
player.innerHTML='<span>02:26</span><audio preload="none" src="one.mp3"></audio><i class="word-audio"><audio preload="none" src="word.mp3"></audio></i>'
box.prepend(player)
const listening=campus(null,null,'ucampus')
assert(listening.listening.endsWith('/one.mp3'),'main recording')
player.querySelector('audio').src='two.mp3'
assert(campus(listening.key,Array(7).fill('test'),'ucampus').error,'switched recording')
player.remove()
assert(notes.count===7 && notes.text.includes('7) ____ end'),'numbered blanks below keyboard')
const words=['a','b','c','d','e','f','g']
assert(campus(notes.key,words,'ucampus').verifyLater && campus(notes.key,words,'ucampus',true).message.startsWith('已填写'),'seven blanks')
for(const input of box.querySelectorAll('input')){
    const mirror=document.createElement('span')
    mirror.style.position='absolute'
    mirror.textContent=input.value
    input.before(mirror)
}
assert(campus(notes.key,words,'ucampus',true).message.startsWith('已填写'),'overlapping text')
box.lastElementChild.firstChild.data='part 1) '
assert(campus(null,null,'ucampus').error,'repeated numbering')
report.textContent+='Campus controls OK '
const generic=Function('location','return ('+practice.toString()+')')({
    origin:'https://study.example',protocol:'https:',hostname:'study.example',pathname:'/lesson',hash:'#1'
})
box.innerHTML='<header>Exercise</header><div class="passage" data-passage-id="p1">A shared paragraph for several questions that remains visible on the first page.</div><p>1/3 What is this?</p><textarea></textarea>'
const reading=generic(null,null,'general')
assert(reading.group && reading.number===1 && reading.material.includes('shared paragraph'),'shared reading')
box.querySelector('.passage').hidden=true
box.querySelector('p').textContent='2/3 What comes next?'
const collapsed=generic(null,null,'general')
assert(collapsed.group===reading.group && !collapsed.material && collapsed.number===2,'collapsed material')
box.querySelector('.passage').hidden=false
box.querySelector('p').textContent='1/3 What is this?'
box.querySelector('textarea').value='handwritten'
assert(generic(reading.key,['test'],'general').error,'generic edit guard')
box.innerHTML='<div class="question">Question 1<canvas width="200" height="90"></canvas></div>'
const canvasQuestion=generic(null,null,'general')
assert(canvasQuestion.reference && canvasQuestion.image && canvasQuestion.bottom>canvasQuestion.top,'automatic visual area')
box.innerHTML='<div class="question">What is the result?<input type="password"></div>'
assert(generic(null,null,'general').error,'protected field')
box.innerHTML='<p>Exercise 2. Choose one.</p><label><input name="choice" type="radio">One</label><label><input name="choice" type="radio">Two</label>'
const exercise=generic(null,null,'general')
assert(exercise.count===2 && generic(exercise.key,['A'],'general').message.startsWith('已填写'),'generic radio')
box.innerHTML='<h3>一.单选题（6题）</h3><p>1、示例题干</p><ul>'+['甲','乙','丙','丁'].map((word,i)=>
    '<li><input type="radio" name="q" style="display:none"><div>'+String.fromCharCode(65+i)+' '+word+'</div></li>').join('')+'</ul>'
assert(practice(null,null).tryGeneral,'unmatched layout')
const hiddenRadio=generic(null,null,'general')
assert(hiddenRadio.count===4 && hiddenRadio.options[2].includes('丙') && hiddenRadio.text.includes('示例题干'),'hidden radio rows')
assert(generic(hiddenRadio.key,['C'],'general').message.startsWith('已填写') && box.querySelectorAll('input')[2].checked,'hidden radio click')
box.innerHTML='<div><span>294</span>:<span>19</span></div><h3>单选题</h3><p>请选择合适的选项</p><ul>'+
    ['甲','乙','丙','丁'].map(word=>'<li><input name="q" type="radio" aria-hidden="true" style="width:0;height:0"><a onclick="this.previousElementSibling.checked=true">'+word+'</a></li>').join('')+'</ul>'
const siblingRadio=generic(null,null,'general')
box.querySelectorAll('span')[1].textContent='18'
assert(siblingRadio.count===4 && generic(siblingRadio.key,['D'],'general').message.startsWith('已填写'),'timer and sibling option')
box.innerHTML='<p>判断题：示例？</p><label><input type="radio" name="a" hidden>正确</label><label><input type="radio" name="a" hidden>错误</label>'
assert(campus(null,null,'ucampus').kind==='判断','judgement labels')
box.innerHTML='<p>多选题：示例？</p><label><input type="checkbox" hidden>甲</label><label><input type="checkbox" hidden>乙</label>'
const hiddenMulti=generic(null,null,'general')
assert(generic(hiddenMulti.key,['A','B'],'general').message.startsWith('已填写'),'hidden multi click')
report.textContent+='Universal OK '
box.innerHTML='<div>一.单选题</div><form id="submitTest"><p>2、请选择合适的答案</p><ul>'+
    ['甲','乙','丙','丁'].map((word,i)=>'<li><input id="answer101'+i+'" name="answer101" type="radio" style="display:none"><label style="display:block;padding:8px" for="answer101'+i+'">'+word+'</label></li>').join('')+'</ul></form>'
const outside=practice(null,null)
assert(outside.kind==='单选' && outside.count===4,'external heading')
const externalTap=practice(outside.key,['C'])
assert(externalTap.touch,'visible label target')
document.elementFromPoint(externalTap.x*innerWidth,externalTap.y*innerHeight).click()
assert(practice(outside.key,['C'],false,true).message.startsWith('已填写'),'external heading selected')
box.innerHTML='<p>单选题</p><form id="submitTest"><p>示例</p><ul>'+
    ['A','B','C','D'].map(letter=>'<li><input hidden type="radio" name="choice" id="answer102'+letter+'"><div><span style="display:inline-block;width:36px;height:36px;color:blue">'+letter+'</span> 选项正文</div></li>').join('')+'</ul></form>'
box.querySelector('#answer102B').checked=true
const hollow=practice(null,null)
assert(!hollow.filled && practice(hollow.key,['B'],false,true).waiting,'hidden checked without highlight')
const badgeTap=practice(hollow.key,['B'])
const badgeHit=document.elementFromPoint(badgeTap.x*innerWidth,badgeTap.y*innerHeight)
assert(badgeTap.touch && badgeHit.innerText==='B','visible badge touch')
badgeHit.style.color='white'
badgeHit.style.backgroundColor='blue'
assert(practice(hollow.key,['B'],false,true).message.startsWith('已填写'),'visible badge confirmation')
report.textContent+='visible badge OK '
report.textContent+='rich editor OK '
report.textContent+='guards OK'
} catch(e) {report.textContent+='FAIL '+e.message}


