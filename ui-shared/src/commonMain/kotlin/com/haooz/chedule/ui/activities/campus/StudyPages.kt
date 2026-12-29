package com.haooz.chedule.ui.activities.campus

import kotlinx.serialization.json.JsonPrimitive
import com.haooz.chedule.data.campus.CampusHomework

internal val currentStudyDirectory = """
    (() => {
        const page = JSON.parse(${studyPageScript()});
        if (page.login) return 'login';
        if (!page.student && !page.frame) return '';
        const u = page.frame ? new URL(page.frame) : location;
        return u.origin + u.pathname;
    })()
""".trimIndent()

/** 用户点击任务后只定位对应行，绝不自动开始、提交、批阅或进入考试。 */
internal fun locateStudyTask(task: CampusHomework, course: String, opened: Boolean): String {
    val menu = if (opened) openChaoxingHomework.replace("entries[0].click();", "return 'choose';")
        else openChaoxingHomework
    return """
        (() => {
          if (location.protocol !== 'https:' || location.port || !/(^|\.)chaoxing\.com$/i.test(location.hostname) ||
              /exam|score|grade|testpaper|submit|answer/i.test(location.pathname) || /考试|成绩|试卷/.test(document.title)) return 'located';
          if (document.querySelector('input[type=password]')) return 'login';
          const name = ${JsonPrimitive(task.title)}, course = ${JsonPrimitive(course)};
          const id = ${JsonPrimitive(task.sourceId)};
          const list = [...document.querySelectorAll('li,tr,.work-item,.workItem,.work-list-item,.task-item,[data-workid],.work-list .item')];
          const identified = list.filter(e => e.getClientRects().length && id && e.getAttribute('data-workid')===id);
          const rows = identified.length ? identified : list.filter(e => e.getClientRects().length &&
            e.innerText.trim().split('\n').some(t=>t.trim()===name));
          if (rows.length===1) {
            rows[0].scrollIntoView({block:'center'});
            rows[0].style.outline = '2px solid #427aff';
            return 'located';
          }
          if (/work|assignment/i.test(location.pathname)) return 'wait';
          const state = JSON.parse(${studyPageScript()});
          if (state.frame) { location.assign(state.frame); return 'frame'; }
          const normalize = s => s.toLowerCase().replace(/[\s·•_\-（）()【】\[\]]/g,'');
          const matches = state.courses.filter(c=>normalize(c.name)===normalize(course));
          if (state.courses.length) {
            if (matches.length !== 1) return 'wait';
            if (matches[0].link) { location.assign(matches[0].link); return 'course'; }
            if (!window.__nexioCourseOpened) {
              window.__nexioCourseOpened = true;
              const step = (taskKey) => JSON.parse(${studyPageScript("course", "COURSE_KEY").replace("\"COURSE_KEY\"", "taskKey")});
              step(matches[0].key);
            }
            return 'course';
          }
          return $menu;
        })()
    """.trimIndent()
}

/** 使用学习通已显示的学生课程卡、分页链接和列表框架。只点击明确的课程入口或列表翻页。 */
fun studyPageScript(action: String = "", target: String = "") = studyPage
    .replace("__ACTION__", JsonPrimitive(action).toString())
    .replace("__TARGET__", JsonPrimitive(target).toString())

private const val studyPage = """
(() => {
  const action = __ACTION__, target = __TARGET__;
  const allowed = u => u.protocol === 'https:' && !u.port && !u.username && !u.password &&
    /(^|\.)chaoxing\.com$/i.test(u.hostname) &&
    !/exam|score|grade|testpaper|logout|delete|submit|dropcourse|exitcourse|remove|publish/i.test(u.pathname);
  const visible = e => e && e.getClientRects().length > 0 && getComputedStyle(e).visibility !== 'hidden';
  const text = e => (e?.innerText || '').trim();
  const clean = s => s.replace(/\s+/g, ' ').trim();
  const result = {courses:[]};
  const done = () => JSON.stringify(result);
  if (!allowed(location) || document.readyState === 'loading' || /考试|成绩|试卷|测验/.test(document.title)) return done();
  const url = raw => {
    if (!raw || /^(?:#|javascript:)/i.test(raw)) return '';
    try { const u = new URL(raw, document.baseURI); return allowed(u) ? u.href : ''; }
    catch (_) { return ''; }
  };
  const all = sel => [...document.querySelectorAll(sel)].filter(visible);
  const body = text(document.body).slice(0,3000);
  if (all('input[type=password]').length || /^(?:passport|passport2)\./.test(location.hostname) ||
      /登录|请重新验证/.test(document.title) || /请先登录|登录已失效|登录超时/.test(body)) {
    result.login = true; return done();
  }
  const workPage = /\/(?:work|homework|assignment)(?:\/|$)/i.test(location.pathname) || /作业列表|我的作业|课程作业/.test(document.title);
  result.work = workPage;
  result.empty = workPage && /暂无(?:任何|相关|课程)?作业|尚无作业|没有作业|暂无数据|未发布作业/.test(body);
  result.filtered = all('.active,.current,[aria-selected=true],.cur').some(e=>/^(未交|未完成|已完成|待提交|已提交|已截止|待完成)$/.test(text(e)));
  const next = all('a,button,[role=button],.next,.page-next').filter(e =>
    !e.closest('form,.disabled,.disable,[aria-disabled=true]') && !e.disabled &&
    (/^(下一页|下页|加载更多)$/.test(text(e)) || e.getAttribute('rel')==='next' ||
     (/^(>|›|»)$/.test(text(e)) && e.closest('.pagination,.page,.pages'))));
  result.next = next.length > 0;
  if (action==='next' && next.length===1) {
    const href = next[0].getAttribute('href');
    if (!href || /^(#|javascript:)/i.test(href) || url(href)) {
      next[0].click(); result.clicked = true;
    }
    return done();
  }
  if (workPage) {
    result.rowCount = all('[data-workid],.work-item,.workItem,.work-list-item,.work-list li,.workList li').length;
    return done();
  }
  const frames = all('iframe[src]').map(f=>url(f.src)).filter(Boolean);
  result.frame = frames.find(u => /\/(?:visit\/courses|courses?|courseList|mycourse|courselist|course-list|space\/course)(?:[./?#]|$)/i.test(new URL(u).pathname)) || '';
  if (all('.active,.current,[aria-selected=true],.cur').some(e=>text(e)==='我教的课')) return done();
  const nodes = new Map();
  function add(card, anchor) {
    if (!visible(card) || card.closest('form') || nodes.size >= 200) return;
    const rawHref = anchor?.getAttribute('href') || card.getAttribute('data-url');
    if (rawHref && !/^(#|javascript:)/i.test(rawHref) && !url(rawHref)) return;
    const heading = card.querySelector('.course-name,.courseName,.course-title,.courseTitle,.course_name,h3,h4,.title,a[title]') || anchor;
    const name = clean(heading?.getAttribute('title') || text(heading).split('\n')[0] || card.querySelector('img')?.alt || '');
    if (!name || name.length > 120 || /^(添加课程|退课|移动到|新建文件夹|课程|课程管理|我学的课|我教的课)$|:\/\/|考试|成绩/.test(name)) return;
    const teacherNode = card.querySelector('.teacher,.teacherName,.teacher-name,.course-teacher,.teacher_name,.courseTeacher,.color3,[class*=teacher i]');
    const teacher = clean(text(teacherNode).replace(/^(?:主讲|任课)?(?:教师|老师)(?:[:：]\s*|\s+)/,'').split('\n')[0]);
    const term = card.getAttribute('data-term') || text(card.querySelector('.term,.semester,.course-term')) ||
      (text(card)+' '+text(document.querySelector('.term.active,.semester.active,select[name=semester] option:checked'))).match(/20\d\d\s*(?:年?[春秋]|[-—至/]\s*20\d\d(?:学年)?[\s第/\-]*[一二12春秋]?)/)?.[0] || '';
    let link = url(rawHref);
    if (link && !/course|studentstudy|\/study|clazzid|mooc2-ans\/visit/i.test(link)) link = '';
    const element = anchor || heading?.closest('a,[onclick]') || heading || card;
    if (!element || element.closest('form') || /移[动入]|退课|删除|加入|选课/.test(text(element).trim().slice(0,4))) return;
    const id = card.getAttribute('data-courseid') || card.getAttribute('courseid') || '';
    const key = JSON.stringify([name,teacher,term,id,link]);
    if (!nodes.has(key)) {
      nodes.set(key,element);
      result.courses.push({name,teacher:teacher.length<80?teacher:'',term,link,key});
    }
  }
  const cards = '.course,.courseItem,.course-item,.course-card,.courseCard,.course_list li,.course-list li,.courseList li,#courseList li,[data-courseid],[courseid]';
  const seen = new Set();
  for (const card of all(cards)) {
    if (card.querySelector(cards)) continue;
    const anchors = [...card.querySelectorAll('a')].filter(e=>visible(e) && !/移动|退课|删除|加入|编辑|管理/.test(text(e)));
    const anchor = anchors.find(a=>/course|studentstudy|clazzid|\/study/i.test(a.getAttribute('href') || '')) ||
      anchors.find(a=>a.querySelector('img') || a.closest('h3,h4,.course-name,.courseName')) || anchors[0];
    if (anchor || /我学的课|我的课程/.test(body)) { add(card,anchor);seen.add(card); }
  }
  for (const a of all('a[href]')) {
    const link = url(a.getAttribute('href'));
    if (!link || !/studentcourse|studentstudy|\/course\/study|\/mooc2-ans\/visit|[?&]clazzid=/i.test(link) || seen.has(a.closest(cards))) continue;
    add(a.closest('li,.course-wrap') || a,a);
  }
  if (action==='course' && nodes.has(target)) {
    nodes.get(target).click(); result.clicked = true;
  }
  result.student = /我学的课|我的课程/.test(body);
  return done();
})()
"""
