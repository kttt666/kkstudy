function practice(expected, answers, site=false, verifyOnly=false, pendingIndex=-1) {
    const yiban = site === true;
    const fail = error => ({error});
    const visible = e => e.getClientRects().length && getComputedStyle(e).visibility !== 'hidden';
    const all = (root, selector) => Array.from(root.querySelectorAll(selector)).filter(visible);
    if (/正式考试|考试中|期末考试|期中考试/.test(document.title) ||
        (!yiban && /交卷|剩余时间|考试倒计时/.test(document.body.innerText))) return fail('仅支持日常练习');
    if(yiban && (location.origin!=='https://exam.yooc.me' ||
        /请完成安全验证|考试须知|确认交卷/.test(document.body.innerText)))return fail('请打开易班练习题');
    const general=site==='general' && !document.querySelector('#submitTest input[id^=answer][type=radio],#submitTest input[id^=answer][type=checkbox]');
    const campus=site==='ucampus' || general;
    const unmatched=error=>({error,tryGeneral:!campus && expected===null});
    function passage(){
        const sections=all(document,'[data-passage],.reading-passage,.passage,.reading-material,[data-material],article');
        const material=sections.filter(e=>!e.querySelector('input,textarea,[contenteditable=true]') &&
            e.innerText.trim().length>=60 && e.innerText.length<=8000);
        return material.length===1?material[0].innerText.trim():'';
    }
    function referenceOnly(){
        const candidates=all(document,'[data-question],.question,.question-item,.exercise,.quiz-question,[class*="question-body"],[class*="question-content"]')
            .filter(e=>{const r=e.getBoundingClientRect();return r.top>=0 && r.bottom<=innerHeight && r.width>40 && r.height>20;});
        const roots=candidates.filter(e=>!candidates.some(child=>child!==e && e.contains(child)));
        if(roots.length!==1)return fail('未能定位单独题区');
        const root=roots[0],rect=root.getBoundingClientRect();
        if(root.querySelector('input[type=password],textarea,input[type=email],input[type=tel],input[autocomplete]'))
            return fail('请单独显示题目');
        const image=all(root,'img,canvas,svg').some(e=>e.getBoundingClientRect().width>48);
        const text=root.innerText.trim();
        if(text.length>5000 || (!image && !/[?？]|单选|多选|判断|填空|简答|选择|choose|select/i.test(text)))return fail('请显示完整练习题');
        if(expected===undefined)return true;
        return {reference:true,kind:'简答',count:1,options:[],filled:false,image,
            text:text+'\n根据题目给出简短参考答案，选择题包含对应选项字母。',
            top:rect.top/innerHeight,bottom:rect.bottom/innerHeight};
    }
    function readCampus(){
        const localCourse=location.origin==='http://127.0.0.1:8290' && location.pathname==='/app/explorationmobile/';
        if (!localCourse && !(location.protocol==='https:' && (general || location.hostname.endsWith('.unipus.cn'))))
            return fail('请打开 U 校园练习');
        const parts=document.body.innerText.split(/上传我的作品/);
        if(general && (document.querySelector('input[type=email],input[type=tel],input[type=search],[autocomplete^=cc-]') ||
            /请完成安全验证|考试须知|确认交卷/.test(parts[0]) ||
            !/练习|题目|单选|多选|判断|填空|简答|答题|习题|作答|[?？]|quiz|exercise|question|choose|complete|fill in/i.test(parts[0])))
            return fail('请打开练习题页');
        const upload=parts.length===2 && /提\s*交/.test(parts[1]);
        if(parts.length>2 || /考试|倒计时|安全验证|验证码|登录|支付|password|sign in/i.test(document.body.innerText) ||
            document.querySelector('input[type=password],input[autocomplete=one-time-code]'))return fail('请打开日常练习');
        const onScreen=e=>{
            const r=e.getBoundingClientRect();
            return r.width>0 && r.height>0 && r.right>0 && r.left<innerWidth && r.bottom>0 && r.top<innerHeight;
        };
        // 键盘会遮住下半页。行内填空保留同一列中纵向滚出屏幕的空，排除左右相邻页。
        const inline=e=>e.matches('input[type=text],input:not([type])');
        const selector='input[type=radio],input[type=checkbox],[role=radio],[role=checkbox]';
        // 隐藏的表单控件保存选中状态，外层标签或同一行的正文负责显示和点击。
        const rows=new Map();
        function choiceRow(input){
            const label=input.labels?.[0];
            if(label && visible(label) && label.getBoundingClientRect().width && label.innerText.trim())return label;
            const next=input.nextElementSibling;
            if(next && visible(next) && next.getBoundingClientRect().width && next.innerText.trim() &&
                !next.matches(selector+',button,textarea,select,input') && !next.querySelector(selector+',button,input,textarea,select') &&
                input.parentElement.querySelectorAll(selector).length===1)return next;
            if(!input.matches('input[type=radio],input[type=checkbox]'))return input;
            const row=input.closest('li,[role=listitem],.option,.answer-item,.option-item') || input.parentElement;
            if(row && row!==document.body && row.querySelectorAll(selector).length===1 &&
                visible(row) && row.innerText.trim() && !row.querySelector('a,button,textarea,select'))return row;
            return input;
        }
        const controls=Array.from(document.querySelectorAll('textarea,input[type=text],input:not([type]),[contenteditable=true],'+selector))
            .filter(e=>!e.parentElement.closest('[role=radio],[role=checkbox]'))
            .filter(e=>{
                if(!e.matches(selector))return visible(e);
                const row=choiceRow(e);
                rows.set(e,row);
                const r=row.getBoundingClientRect();
                return visible(row) && r.width>0 && r.height>0 && r.right>0 && r.left<innerWidth;
            })
            .filter(e=>!(rows.get(e)||e).closest('[aria-hidden=true],nav,[role=search]') && (upload || rows.has(e) || onScreen(e) ||
                (inline(e) && e.getBoundingClientRect().right>0 && e.getBoundingClientRect().left<innerWidth)));
        if(controls.some(e=>e.disabled || (e.readOnly && !rows.has(e)) || e.closest('[aria-disabled=true]')))
            return fail('当前作答控件不可编辑');
        if(!controls.length || (!upload && !controls.some(e=>onScreen(rows.get(e)||e))))
            return fail('请显示可编辑的作答区');
        const first=controls[0];
        const inlineGroup=controls.length>1 && controls.every(inline);
        if(inlineGroup && new Set(controls.map(e=>e.closest('form,fieldset,[role=group]'))).size>1)
            return fail('当前包含多个填空题组');
        const type=e=>e.getAttribute('role') || e.type;
        const radio=type(first)==='radio', multi=type(first)==='checkbox';
        const options=radio || multi;
        if(controls.some(e=>type(e)!==type(first)) || (upload && controls.length!==1))
            return fail('当前包含多种作答区，请单独显示一道题');
        if(options && (controls.length<2 || controls.length>26 ||
            new Set(controls.map(e=>e.name||'')).size>1 ||
            new Set(controls.map(e=>e.closest('fieldset,[role=radiogroup],[role=group]'))).size>1))
            return fail('请完整显示一组选项');
        if(!options && controls.length>1 && !controls.every(e=>e.tagName==='INPUT'))
            return fail('请单独显示一道简答题');
        if(controls.some(e=>/搜索|评论|笔记|用户名|密码|search|comment|password/i.test(e.placeholder||'')))
            return fail('当前不是作答框');
        const labels=options?controls.map(e=>(rows.get(e).innerText || e.getAttribute('aria-label') || '').trim()):[];
        if(options && (labels.some(s=>!s) || new Set(labels).size!==labels.length))
            return fail('无法对应选项与文字');
        let prompt=parts[0].replace(/^\s*Discussion\s*/i,'').trim();
        if(!upload){
            // 只读当前页可见文本。按文档顺序标出句中空格，保留空格后面的题干。
            const walker=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT|NodeFilter.SHOW_ELEMENT);
            const range=document.createRange();
            const lines=[];
            const fieldTop=(rows.get(first)||first).getBoundingClientRect().top;
            const clock=/^\s*\d{1,3}\s*[:：]\s*\d{2}(\s*[:：]\s*\d{2})?\s*$/;
            // U 校园用重叠的文字节点测量输入宽度，跳过与原值、位置都匹配的副本。
            const normalize=s=>s.trim().replace(/\s+/g,' ');
            const mirrors=inlineGroup?controls.filter(e=>e.value.trim()).map(e=>({
                text:normalize(e.value),rect:e.getBoundingClientRect()
            })):[];
            for(let node=walker.nextNode();node;node=walker.nextNode()){
                if(node.nodeType===Node.ELEMENT_NODE){
                    if(controls.includes(node) && node.tagName==='INPUT' && !options)lines.push('____');
                    continue;
                }
                if(!node.data.trim() || node.parentElement.closest('textarea,button,script,style,nav,[contenteditable=true],[aria-hidden=true]'))continue;
                if(node.parentElement.closest('[role=timer],.countdown,.count-down,.timer') ||
                    (/^[\d\s:：]+$/.test(node.data) && (clock.test(node.parentElement.textContent) ||
                        clock.test(node.parentElement.parentElement?.textContent))))continue;
                range.selectNodeContents(node);
                const r=range.getBoundingClientRect();
                if(r.right<=0 || r.left>=innerWidth || !r.width || (!inlineGroup && (r.top>=innerHeight || r.bottom<=0)))continue;
                if((options || first.tagName!=='INPUT') && r.top>=fieldTop)continue;
                const line=node.data.trim();
                if(mirrors.some(m=>m.text===normalize(line) && r.right>m.rect.left && r.left<m.rect.right &&
                    r.bottom>m.rect.top && r.top<m.rect.bottom))continue;
                if(!/^(提\s*交|上一题|下一题|保存|重做|\d+:\d{2}|\d+(\.\d+)?x)$/.test(line))lines.push(line);
            }
            prompt=lines.join(' ').trim();
            const markers=inlineGroup?prompt.split('____').slice(0,-1).map(part=>part.match(/(?:^|\D)(\d{1,3})\s*[)）.、]\s*$/)?.[1]):[];
            const sequence=markers.length===controls.length && markers.every((n,i)=>Number(n)===i+1);
            if(markers.some(Boolean) && !sequence)return fail('填空编号不连续，未操作');
            const numbered=sequence || /\d+\s*\/\s*\d+|\d+[.、)]/.test(prompt);
            const instruction=/[?？]|填写|选择|填空|回答|根据|\b(choose|complete|answer|write|select|fill|describe|translate)\b/i.test(prompt);
            if(!numbered && !instruction && !/请输入答案/.test(first.placeholder||'') &&
                !/单选题|多选题|判断题|简答题|exercise|quiz/i.test(prompt))return fail('未识别到练习题干');
            if(!options && controls.length>1 && !sequence && !/填空|blanks?|complete|fill/i.test(prompt) && !controls.every(e=>/答案|blank/i.test(e.placeholder||'')))
                return fail('无法确认多个输入框属于同一道题');
        }
        if(!prompt || prompt.length>6000 || !/[a-z\u4e00-\u9fff]/i.test(prompt))return fail('请显示完整题干');
        const kind=multi?'多选':radio?(controls.length===2 && /判断|是非/.test(prompt)?'判断':'单选'):first.tagName==='INPUT'?'填空':'简答';
        const limits=controls.map(e=>e.maxLength>0?e.maxLength:upload?500:0);
        const hint=options?'':inlineGroup?'按空格顺序只给出缺失的词、短语或数字，保持原文语言，不重复空格前后的内容。':
            upload?'双人讨论写成简短的 A/B 对话。':'只回答当前题目，按题意简短作答，不加题号或解释。';
        const lengthHint=limits.some(Boolean)?'各框字符上限（0 表示未指定）：'+limits.join(','):'';
        const data={items:controls,rows,kind,labels,limits,upload,text:prompt+'\n'+hint+lengthHint};
        const page=prompt.match(/\b(\d+)\s*\/\s*(\d+)\b/);
        if(page && !upload && +page[1]>0 && +page[1]<= +page[2]){
            data.number=+page[1];
            data.total=+page[2];
        }
        if(expected===undefined)return data;
        if(site==='ucampus'){
            // 听力正文和单词发音共用音频控件，只选当前题的材料播放器。
            const players=all(document,'.audio-material-wrapper').filter(e=>{
                const rect=e.getBoundingClientRect();
                return rect.right>0 && rect.left<innerWidth && !e.closest('.word-audio,[aria-hidden=true]');
            });
            const tracks=players.flatMap(e=>Array.from(e.querySelectorAll('audio')))
                .filter(a=>!a.closest('.word-audio'));
            if(players.length && !tracks.length)return fail('听力音频尚未就绪');
            if(tracks.length){
                const urls=tracks.map(a=>a.currentSrc || a.src || a.querySelector('source')?.src);
                if(!urls[0] || new Set(urls).size!==1)return fail('请单独显示一段听力材料');
                data.listening=urls[0];
            }
        }
        // 课程插图可能是图片、画布或背景图。只截取题干上方的素材区。
        const top=(rows.get(first)||first).getBoundingClientRect().top;
        const media=all(document,'img,canvas,svg,div,figure,section').filter(e=>{
            const rect=e.getBoundingClientRect();
            if(rect.width<48 || rect.height<36 || rect.top>=top || e.contains(first))return false;
            if(!upload && (!onScreen(e) || rect.bottom>top+2))return false;
            if(e.matches('img,canvas,svg'))return true;
            return rect.width>innerWidth*.35 && rect.height>70 && getComputedStyle(e).backgroundImage.includes('url(');
        });
        const bounds=media.map(e=>e.getBoundingClientRect());
        const sources=media.map(e=>e.tagName==='IMG'?e.src+'|'+e.currentSrc:getComputedStyle(e).backgroundImage);
        data.media=sources.map(src=>{
            return [src.length,src.slice(0,120),src.slice(-64)];
        });
        data.image=bounds.length>0;
        if(data.number && data.image && media.every(e=>!e.matches('canvas,svg')) &&
            sources.every(src=>src!=='|' && src.length<1024)){
            data.group=JSON.stringify([location.pathname,location.hash,data.total,sources]);
        }
        if(data.image){
            data.top=Math.min(...bounds.map(b=>b.top))/innerHeight;
            data.bottom=Math.max(...bounds.map(b=>b.bottom))/innerHeight;
        }
        return data;
    }
    const exercise=campus?readCampus():null;
    if(exercise?.error){
        if(exercise.error==='请显示可编辑的作答区' || exercise.error==='无法对应选项与文字'){
            const reference=referenceOnly();
            return reference?.error?exercise:reference;
        }
        return exercise;
    }
    if(campus && expected===undefined)return true;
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
    const roots = campus?[document.body]:yiban?yoocRoots():forms.length ? forms : all(document,'.answer-item,.singleQuesId,.wid750.pad30')
        .filter(e => !e.closest('.ans-cc-exam') && !e.closest('ul.answerList'))
        .filter(e => !all(e,'.singleQuesId').length);
    const candidates = roots.filter(inView);
    if (!candidates.length)return unmatched('没有识别到题目区域');
    if (candidates.length !== 1) return fail('可见题目区域 '+candidates.length+' 个，请完整显示一道练习题');
    const root = candidates[0];
    if (forms.length && all(root,'ul.answerList').length>1) return fail('当前表单包含多组题目，未操作');
    const text = campus?exercise.text:root.innerText.trim();
    if (!text || text.length > 6000) return fail('题目为空或过长');
    const heading = text.slice(0,80) + ' ' + (root.querySelector('.quesType,.answer-title .gray,.type,.questionType')?.innerText || '');
    const types = {单选:'单选',单项选择:'单选',多选:'多选',多项选择:'多选',判断:'判断',是非:'判断',填空:'填空',简答:'简答',问答:'简答'};
    const label = heading.match(/单项选择|多项选择|单选|多选|判断|是非|填空|简答|问答/);
    // 有的练习将题型标题放在表单外，按同组控件和可见选项行绑定，避免依赖标题位置。
    const formControls=campus?[]:Array.from(root.querySelectorAll('input[type=radio],input[type=checkbox]'))
        .filter(e=>visible(e.closest('li,[role=listitem]') || e.parentElement));
    const formRows=formControls.map(input=>input.closest('li,[role=listitem]') || input.parentElement);
    const grouped=formControls.length>=2 && formControls.length<=26 &&
        new Set(formControls.map(e=>e.type)).size===1 && new Set(formControls.map(e=>e.name)).size===1 &&
        new Set(formRows).size===formRows.length && new Set(formRows.map(e=>e.parentElement)).size===1 &&
        formRows.every(row=>root.contains(row) && visible(row) && row.innerText.trim());
    const formKind=grouped?(formControls[0].type==='checkbox'?'多选':'单选'):null;
    const outsideLabel=root.previousElementSibling?.innerText?.slice(0,80).match(/单项选择|多项选择|单选|多选|判断|是非|填空|简答|问答/);
    const kind = campus?exercise.kind:label?types[label[0]]:formKind || (outsideLabel && types[outsideLabel[0]]);
    if (!kind) return unmatched('未识别题型，未操作');
    const choice = ['单选','多选','判断'].includes(kind);
    let items = campus?exercise.items:[];
    const selectors = yiban && choice ? ['ul > li','ol > li'] : choice ?
        ['ul.answerList > li','ul.answerList li','.answerList .answer-item','label.option-item','.Answer','.singleChoice,.multiChoice,.trueOrFalse','[role=radio],[role=checkbox]'] :
        ['textarea,input[type=text],input:not([type])[name^=blank],[contenteditable=true]'];
    for (const selector of selectors) {
        if(campus)break;
        items = all(root,selector);
        if (items.length) break;
    }
    const letterRows=choice && root.id==='submitTest' && formControls.length>=2 &&
        formControls.every((input,i)=>/^answer\d+[A-Z]$/i.test(input.id) &&
            input.id.toUpperCase().endsWith(String.fromCharCode(65+i)) && formRows[i].contains(input));
    if(letterRows || (grouped && choice && (!label || !items.length)))items=formRows;
    if(!campus && choice && !items.length && outsideLabel){
        const lists=all(root,'ol,ul,[role=list]').filter(e=>inView(e) && e.children.length>=2);
        if(lists.length===1 && Array.from(lists[0].children).every(e=>e.matches('li,[role=listitem]') &&
            e.querySelector('input[type=radio],input[type=checkbox],[role=radio],[role=checkbox]')))
            items=Array.from(lists[0].children);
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
    if(!count)return unmatched('未定位到作答控件');
    if (!count || (choice && (count<2 || count>26)) || (kind==='判断' && count!==2) ||
        (kind==='简答' && count!==1)) return fail('未找到匹配的选项或输入框，识别数量 '+count+'');
    if (expected === undefined) return true;
    // 手机端题页的隐藏 input 可能已勾选，但可见圆圈仍为空。以字母标记的样式为准。
    const badges=new Map();
    if(letterRows){
        for(const [i,row] of items.entries()){
            const letter=String.fromCharCode(65+i);
            const badge=all(row,'*').find(node=>node.innerText?.trim()===letter &&
                node.getBoundingClientRect().width>0 && !node.matches('input,button'));
            if(badge)badges.set(row,badge);
        }
        if(badges.size!==items.length)return fail('未能定位全部选项字母，请核对页面');
    }
    const selected = e => {
        if(badges.has(e)){
            const badge=badges.get(e);
            const style=getComputedStyle(badge);
            const marked=badge.closest('[aria-checked=true],[aria-selected=true],.cur,.checked,.selected,.on,.active,.choose_on');
            return style.color==='rgb(255, 255, 255)' || (marked!==null && e.contains(marked));
        }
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
        let option=(campus?exercise.labels[i]:e.innerText).trim().replace(/\s+/g,' ');
        if(yiban)option=option.replace(new RegExp('^'+letters[i]+'[.、．:：]'),'').trim();
        return letters[i]+'：'+option;
    }) : [];
    const area = root.getBoundingClientRect();
    const image = campus?exercise.image:all(root,'img').some(e => e.width>48 && e.height>36);
    // 快照仅在题页核对，避免覆盖等待模型期间手动修改的内容。
    const material=expected===undefined?'':passage();
    const identity=campus?[location.hash,exercise.media,material]:[roots.indexOf(root),material];
    if(exercise?.listening)identity.push(exercise.listening);
    const key = JSON.stringify([location.pathname,identity,kind,text,options,count,original]);
    const info = {kind,text,count,options,key,filled,attachment,image,
        top:campus?exercise.top:area.top/innerHeight,bottom:campus?exercise.bottom:area.bottom/innerHeight};
    if(material)info.material=material;
    if(exercise?.listening)info.listening=exercise.listening;
    if(campus && exercise.group){
        info.group=exercise.group;
        info.number=exercise.number;
    }else if(campus){
        const group=document.querySelector('[data-passage-id],[data-material-id]');
        const id=group?.dataset.passageId || group?.dataset.materialId;
        if(id){
            info.group=JSON.stringify([location.origin,location.pathname,id]);
            if(exercise.number)info.number=exercise.number;
        }
    }
    if (expected === null) return info;
    if(verifyOnly){
        const snapshot=JSON.parse(expected);
        snapshot[6]=original;
        if(JSON.stringify(snapshot)!==key)return fail('已切换题目，无法核对原题');
        if(!choice)return original.every((v,i)=>v.trim()===answers[i].trim())?
            {message:'已填写，请核对'}:fail('页面未保留文字，请核对');
        const same=original.every((on,i)=>on===answers.includes(letters[i]));
        return {waiting:!same,message:same?'已填写，请核对':'已点击选项，请核对页面'};
    }
    // 只等待刚操作的这一项。题目或其他选项发生变化时立即停止。
    if (kind==='多选' && pendingIndex>=0 && pendingIndex<count && key!==expected) {
        const before = JSON.parse(expected);
        before[6][pendingIndex] = !before[6][pendingIndex];
        if (JSON.stringify(before)===key) return {waiting:true};
    }
    if (key!==expected || attachment || items.some(e => !e.isConnected || e.disabled || (!choice && e.readOnly) ||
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
            const formInput=grouped && formRows[pos]===item?formControls[pos]:null;
            const peer=formInput?.nextElementSibling;
            const visibleOption=peer && !formInput.getBoundingClientRect().width &&
                peer.getBoundingClientRect().width && peer.innerText.trim() && !peer.matches('button,input,select,textarea') &&
                !peer.querySelector('button,input,select,textarea');
            // 此模板整行处理触摸，序号和正文都没有独立的单选按钮。
            if (badges.has(item) || visibleOption || (!yiban && (kind==='多选' || item.matches('.answerList.radioList')) &&
                    item.querySelector('.No') && item.querySelector('.answerInfo') &&
                    !item.querySelector('input:not([type=hidden]),button,a,[role=radio],[role=checkbox]'))) {
                const clickRow=badges.has(item)?item:visibleOption?peer:item;
                const rect = (badges.get(item)||clickRow).getBoundingClientRect();
                const left = Math.max(0, rect.left), right = Math.min(innerWidth, rect.right);
                const top = Math.max(0, rect.top), bottom = Math.min(innerHeight, rect.bottom);
                const x = (left+right)/2, y = (top+bottom)/2;
                const hit = document.elementFromPoint(x,y);
                if (right-left < 12 || bottom-top < 12 || !hit || !clickRow.contains(hit)) {
                    if (kind!=='多选') return fail('选项被遮挡，请调整页面后重试');
                    // 滚动后等待布局稳定，下一次读取重新核对题目和目标位置。
                    item.scrollIntoView({block:'center',inline:'nearest',behavior:'instant'});
                    const previous = changes.indexOf(pos)-1;
                    return {scrolled:true, nextKey:previous<0 ? key : nextSelection(changes[previous])};
                }
                if (hit.closest('a[href]:not([href="#"]):not([href="javascript:;"]):not([href="javascript:void(0)"]),button,[aria-disabled=true]')) return fail('选项被遮挡，请调整页面后重试');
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
            if(campus && exercise.rows.has(item)){
                const row=exercise.rows.get(item);
                const sibling=item.nextElementSibling;
                if(row!==item && row.control===item)target=row;
                else if(sibling && row.contains(sibling) && sibling.matches('div,span,p,a:not([href])') &&
                    sibling.innerText.trim() && (sibling.hasAttribute('onclick') || sibling.tabIndex>=0))target=sibling;
                else if(row!==item && row.hasAttribute('onclick') && !row.matches('a[href],button'))target=row;
            }
            target.click();
            if(!yiban && kind==='多选' && selected(item)===original[pos]) {
                return {nextKey:nextSelection(pos),pendingIndex:pos};
            }
        }
    } else {
        if(campus && answers.some((answer,i)=>exercise.limits[i]>0 && answer.length>exercise.limits[i]))
            return fail('答案超出字数限制');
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
    if(campus && !choice){
        if(exercise.upload)items[0].scrollIntoView({block:'center'});
        return {verifyLater:true};
    }
    const verified = items.every((e,i) => e.isConnected &&
        (choice ? selected(e)===answers.includes(letters[i]) : value(e).trim()===answers[i].trim()));
    if(choice && !verified && (yiban || kind!=='多选'))return {verifyLater:true};
    return {message:verified?'已填写，请核对':'已尝试填写，页面未确认，请手动核对'};
}




