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
report.textContent+='rich editor OK '
report.textContent+='guards OK'
} catch(e) {report.textContent+='FAIL '+e.message}


