function practice(expected, answers, yiban=false, verifyOnly=false, pendingIndex=-1) {
    const fail = error => ({error});
    const visible = e => e.getClientRects().length && getComputedStyle(e).visibility !== 'hidden';
    const all = (root, selector) => Array.from(root.querySelectorAll(selector)).filter(visible);
    if (/正式考试|考试中|期末考试|期中考试/.test(document.title) ||
        (!yiban && /交卷|剩余时间|考试倒计时/.test(document.body.innerText))) return fail('仅支持日常练习');
    if(yiban && (location.origin!=='https://exam.yooc.me' ||
        /请完成安全验证|考试须知|确认交卷/.test(document.body.innerText)))return fail('请打开易班练习题');
    const inView=e=>{
        const box=e.getBoundingClientRect();
        return box.bottom>0 && box.top<innerHeight && box.right>0 && box.left<innerWidth;
    };
    // 优课页有题目、选项和底部翻页列表，仅取同时含题型和作答控件的最小容器。
    const yoocRoots=()=>{
        const containers=new Set();
        for(const marker of all(document,'div,span,p,h1,h2,h3,h4,h5,h6,dt,strong,b,em,label')){
            if(!/^(单选|多选|判断|填空|简答|单项选择|多项选择)题$/.test(marker.innerText.trim()))continue;
            let parent=marker.parentElement;
            while(parent && parent!==document.body){
                if(/上一题|下一题|交卷/.test(parent.innerText))break;
                if(all(parent,'ul > li,ol > li').length>=2 || all(parent,'textarea,input[type=text],[contenteditable=true]').length){
                    containers.add(parent);
                    break;
                }
                parent=parent.parentElement;
            }
        }
        return [...containers];
    };
    // 公开课的选项也可能带有题目布局的类名，优先按整张表单取题。
    const forms = all(document,'#submitTest').filter(e=>!e.closest('.ans-cc-exam'));
    const roots = yiban?yoocRoots():forms.length ? forms : all(document,'.answer-item,.singleQuesId,.wid750.pad30')
        .filter(e => !e.closest('.ans-cc-exam') && !e.closest('ul.answerList'))
        .filter(e => !all(e,'.singleQuesId').length);
    const candidates = roots.filter(inView);
    if (candidates.length !== 1) return fail('可见题目区域 '+candidates.length+' 个，请完整显示一道练习题');
    const root = candidates[0];
    if (forms.length && all(root,'ul.answerList').length>1) return fail('当前表单包含多组题目，未操作');
    const text = root.innerText.trim();
    if (!text || text.length > 6000) return fail('题目为空或过长');
    const heading = text.slice(0,80) + ' ' + (root.querySelector('.quesType,.answer-title .gray,.type,.questionType')?.innerText || '');
    const types = {单选:'单选',单项选择:'单选',多选:'多选',多项选择:'多选',判断:'判断',是非:'判断',填空:'填空',简答:'简答',问答:'简答'};
    const label = heading.match(/单项选择|多项选择|单选|多选|判断|是非|填空|简答|问答/);
    const kind = label && types[label[0]];
    if (!kind) return fail('未识别题型，未操作');
    const choice = ['单选','多选','判断'].includes(kind);
    let items = [];
    const selectors = yiban && choice ? ['ul > li','ol > li'] : choice ?
        ['ul.answerList > li','ul.answerList li','.answerList .answer-item','label.option-item','.Answer','.singleChoice,.multiChoice,.trueOrFalse','[role=radio],[role=checkbox]'] :
        ['textarea,input[type=text],input:not([type])[name^=blank],[contenteditable=true]'];
    for (const selector of selectors) {
        items = all(root,selector);
        if (items.length) break;
    }
    if (!yiban && kind==='多选' && !items.length) {
        // 不同课程的多选行类名不同，序号和正文必须能一一对应。
        const numbers = all(root,'.No');
        const rows = numbers.map(node=>node.closest('.answerList,.multipleChoice,.checkList,.checkboxList') || node.parentElement);
        if (rows.length >= 2 && new Set(rows).size===rows.length &&
                rows.every(row=>row && root.contains(row) && row.querySelectorAll('.No').length===1 &&
                    row.querySelector('.answerInfo'))) {
            items = rows;
        } else {
            items = all(root,'.multipleChoice,.checkboxList,.checkList,.answerList')
                .filter(row=>!row.querySelector('.multipleChoice,.checkboxList,.checkList,.answerList') &&
                    row.querySelector('.answerInfo,.No,input[type=checkbox]'));
        }
        if (!items.length) {
            const names = new Set();
            for (const node of all(root,'[class]')) {
                for (const name of node.classList) {
                    if (/^[a-zA-Z_-]{1,30}$/.test(name) && /answer|choi|check|option|list|multi|select/i.test(name)) names.add(name);
                }
            }
            return fail('多选未识别到选项控件 '+Array.from(names).slice(0,10).join(' '));
        }
    }
    // 支持普通同源富文本编辑器，保留附件与图片。
    if(!choice && !items.length){
        const editors=all(root,"#ananas-editor-answer iframe,iframe[id^=ueditor_],.editorItem iframe");
        for(const editor of editors){
            const doc=editor.contentDocument;
            if(!doc || !doc.body || !doc.body.isContentEditable)return fail("编辑器不可用");
            items.push(doc.body);
        }
    }
    const count = items.length;
    if (!count || (choice && (count<2 || count>26)) || (kind==='判断' && count!==2) ||
        (kind==='简答' && count!==1)) return fail('未找到匹配的选项或输入框，识别数量 '+count+'');
    if (expected === undefined) return true;
    const selected = e => {
        const state = ':checked,[aria-checked=true],[aria-selected=true],.cur,.checked,.selected,.on,.active,.check_answer,.choose_on'+
            (yiban?',.chosen,.is-checked,.is-selected,.current,.checked-item':'');
        if(e.matches(state) || e.querySelector(state))return true;
        if(!yiban)return false;
        return [e,...e.querySelectorAll('[class]')].some(node=>
            Array.from(node.classList).some(name=>/(^|[-_])(checked|selected|chosen|active|checkedmark)([-_]|$)/i.test(name)));
    };
    const value = e => (e.isContentEditable ? e.innerText : e.value) || '';
    const attachment = !choice && items.some(e=>e.isContentEditable &&
        e.querySelector("img,video,audio,object,table,a,iframe,svg,math,canvas"));
    const original = items.map(e=>choice ? selected(e) : value(e));
    const filled = attachment || original.some(x=>choice ? x : !!x.trim());
    const letters = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ'.slice(0,count);
    const options = choice ? items.map((e,i)=>{
        let option=e.innerText.trim().replace(/\s+/g,' ');
        if(yiban)option=option.replace(new RegExp('^'+letters[i]+'[.、．:：]'),'').trim();
        return letters[i]+'：'+option;
    }) : [];
    const area = root.getBoundingClientRect();
    const image = all(root,'img').some(e => e.width>48 && e.height>36);
    // 快照仅在题页核对，避免覆盖等待模型期间手动修改的内容。
    const key = JSON.stringify([location.pathname,roots.indexOf(root),kind,text,options,count,original]);
    const info = {kind,text,count,options,key,filled,attachment,image,top:area.top/innerHeight,bottom:area.bottom/innerHeight};
    if (expected === null) return info;
    if(verifyOnly){
        const snapshot=JSON.parse(expected);
        snapshot[6]=original;
        if(JSON.stringify(snapshot)!==key)return fail('已切换题目，无法核对原题');
        const same=original.every((on,i)=>on===answers.includes(letters[i]));
        return {waiting:!same,message:same?'已填写，请核对':'已点击选项，请核对页面'};
    }
    // 只等待刚操作的这一项。题目或其他选项发生变化时立即停止。
    if (kind==='多选' && pendingIndex>=0 && pendingIndex<count && key!==expected) {
        const before = JSON.parse(expected);
        before[6][pendingIndex] = !before[6][pendingIndex];
        if (JSON.stringify(before)===key) return {waiting:true};
    }
    if (key!==expected || attachment || items.some(e => !e.isConnected || e.disabled || e.readOnly ||
        e.closest('[aria-disabled=true]') || e.querySelector('input:disabled')))
        return fail('题目或答案已变化，或页面不能编辑');
    if (!Array.isArray(answers) || !answers.length || !answers.every(x => typeof x==='string' && x.trim() && x.trim()!=='?'))
        return fail('答案格式错误');
    if (choice) {
        const positions = answers.map(x => letters.indexOf(x));
        if ((kind!=='多选' && answers.length!==1) || new Set(answers).size!==answers.length ||
            answers.some((x,i)=>x.length!==1 || positions[i]<0)) return fail('答案超出选项范围');
        // 单选与判断由页面切换选项，多选才需要逐个取消多余项。
        const changes=positions.filter(i=>!original[i]);
        if(kind==='多选')original.forEach((on,i)=>{if(on && !positions.includes(i))changes.push(i);});
        if(!changes.length)return {message:'答案一致，已保留'};
        if (changes.some(i=>items[i].matches("button,[type=submit],a") || items[i].querySelector("button[type=submit]")))
            return fail("不支持此控件");
        // 每次只预期一个选项改变。下一轮重新读取题目和所有选项，再决定是否继续。
        const nextSelection = pos => {
            const snapshot = JSON.parse(key);
            for (const changed of changes) {
                snapshot[6][changed] = !original[changed];
                if (changed === pos) break;
            }
            return JSON.stringify(snapshot);
        };
        // 包裹原生复选框的无障碍标签与其内部控件代表同一项。
        const boxes = new Map();
        if (!yiban && kind==='多选') {
            for (const pos of changes) {
                const row = items[pos];
                const controls = Array.from(row.querySelectorAll('input[type=checkbox],[role=checkbox]'))
                    .filter(node=>!node.querySelector('input[type=checkbox],[role=checkbox]'));
                if (controls.length>1) return fail('选项内存在多个复选框，请手动核对');
                if (controls.length && !row.matches('label')) boxes.set(row,controls[0]);
            }
        }
        for (const pos of changes) {
            const item = items[pos];
            if (!item.isConnected || selected(item)!==original[pos]) return fail('选项状态发生变化，请核对');
            // 此模板整行处理触摸，序号和正文都没有独立的单选按钮。
            if (!yiban && (kind==='多选' || item.matches('.answerList.radioList')) &&
                    item.querySelector('.No') && item.querySelector('.answerInfo') &&
                    !item.querySelector('input:not([type=hidden]),button,a,[role=radio],[role=checkbox]')) {
                const rect = item.getBoundingClientRect();
                const left = Math.max(0, rect.left), right = Math.min(innerWidth, rect.right);
                const top = Math.max(0, rect.top), bottom = Math.min(innerHeight, rect.bottom);
                const x = (left+right)/2, y = (top+bottom)/2;
                const hit = document.elementFromPoint(x,y);
                if (right-left < 12 || bottom-top < 12 || !hit || !item.contains(hit)) {
                    if (kind!=='多选') return fail('选项被遮挡，请调整页面后重试');
                    // 滚动后等待布局稳定，下一次读取重新核对题目和目标位置。
                    item.scrollIntoView({block:'center',inline:'nearest',behavior:'instant'});
                    const previous = changes.indexOf(pos)-1;
                    return {scrolled:true, nextKey:previous<0 ? key : nextSelection(changes[previous])};
                }
                if (hit.closest('a,button,[aria-disabled=true]')) return fail('选项被遮挡，请调整页面后重试');
                const action = {touch:true,x:x/innerWidth,y:y/innerHeight};
                if (kind==='多选') {
                    action.nextKey = nextSelection(pos);
                    action.pendingIndex = pos;
                }
                return action;
            }
            let target = item;
            if (!yiban && kind !== '多选' && !item.matches('input,label,[role=radio]')) {
                // 部分模板只监听内部单选控件。点击一次，由事件冒泡通知外层。
                const radios = item.querySelectorAll('input[type=radio]');
                if (radios.length > 1) return fail('选项内存在多个单选控件，请手动核对');
                const inner = radios[0] || item.querySelector('[role=radio],.singleChoice,.trueOrFalse,.Answer,[onclick]') ||
                    item.querySelector('label,em');
                if (inner && !inner.closest('a,button,[aria-disabled=true]') &&
                    !inner.matches('input:not([type=radio]),:disabled') &&
                    (inner.tagName !== 'LABEL' || (inner.control && item.contains(inner.control)))) {
                    target = inner;
                }
            }
            if (boxes.has(item)) target = boxes.get(item);
            target.click();
            if(!yiban && kind==='多选' && selected(item)===original[pos]) {
                return {nextKey:nextSelection(pos),pendingIndex:pos};
            }
        }
    } else {
        if (answers.length!==count || items.some((e,i)=>e.maxLength>=0 && answers[i].length>e.maxLength))
            return fail('答案个数或长度不符');
        if(original.every((x,i)=>x.trim()===answers[i].trim()))return {message:'答案一致，已保留'};
        for (let i=0;i<count;i++) {
            const field = items[i];
            if (!field.isConnected || value(field)!==original[i]) return fail('输入框发生变化，请核对');
            if(original[i].trim()===answers[i].trim())continue;
            if (field.isContentEditable) {
                const doc=field.ownerDocument;
                const content=doc.createDocumentFragment();
                answers[i].split(/\r?\n/).forEach((line,n)=>{
                    if(n)content.appendChild(doc.createElement("br"));
                    content.appendChild(doc.createTextNode(line));
                });
                field.replaceChildren(content);
            }
            else {
                const proto = field.tagName==='INPUT' ? HTMLInputElement.prototype : HTMLTextAreaElement.prototype;
                Object.getOwnPropertyDescriptor(proto,'value').set.call(field,answers[i]);
            }
            for (const type of ['input','change']) field.dispatchEvent(new Event(type,{bubbles:true}));
        }
    }
    const verified = items.every((e,i) => e.isConnected &&
        (choice ? selected(e)===answers.includes(letters[i]) : value(e).trim()===answers[i].trim()));
    if(choice && !verified && (yiban || kind!=='多选'))return {verifyLater:true};
    return {message:verified?'已填写，请核对':'已尝试填写，页面未确认，请手动核对'};
}




