package com.haooz.chedule.ui.activities.campus

/** 只从可见作业行读取；跳转地址仅在本次会话内使用，不写入任务存储。 */
val readChaoxingHomework = """
    (() => {
      const result = [];
      const seen = new Set();
      function read(doc, depth) {
        const { protocol, hostname, pathname } = doc.location;
        if (protocol !== 'https:' || doc.location.port || !/(^|\.)chaoxing\.com$/i.test(hostname) ||
            /exam|score|grade|testpaper/i.test(pathname) || /考试|成绩|试卷|测验/.test(doc.title) || depth > 3) return;
        const visible = el => el.getClientRects().length && el.ownerDocument.defaultView.getComputedStyle(el).visibility !== 'hidden';
        const workPage = /work|homework|assignment/i.test(pathname) ||
            /作业列表|我的作业|课程作业/.test(doc.title);
        const selector = workPage ? 'li,tr,.work-item,.workItem,.work-list-item,.task-item,[data-workid],.work_list .item,.work-list .item,.work-list-item-wrap' :
            '.work-list li,.workList li,.work-list tr,.work-item,.workItem,.work-list-item,.task-item,[data-workid]';
        for (const row of doc.querySelectorAll(selector)) {
          if (result.length >= 200 || !visible(row)) continue;
          const text = row.innerText.trim();
          if (!text || text.length > 640 || /考试|测验|试卷/.test(text)) continue;
          const lines = text.split(/\n+/).map(s => s.trim()).filter(Boolean);
          const heading = row.querySelector('.work-title,.workName,.workTitle,.work_name,.work-name,.title,h3,h4,a[title],td:first-child');
          const title = (heading?.innerText?.trim() || lines[0] || '').split('\n')[0].trim();
          if (/成绩|得分|分数|评分|满分/.test(title)) continue;
          const detail = text.replace(title,'');
          const status = /已打回|打回重做|退回重做/.test(detail) ? '已退回' :
            /未做|待做/.test(detail) ? '未完成' :
            detail.match(/未完成|待完成|未提交|待提交|已提交|已完成|已截止|已过期|已批阅|待批阅|已退回|未交|已交|进行中|已结束|未开始|已批改/)?.[0] || '';
          const deadline = detail.match(/(?:截止(?:日期|时间)?|结束时间|到期时间|至|~|～|—)\s*[:：]?\s*(\d{4}[-/.年]\d{1,2}[-/.月]\d{1,2}日?(?:\s+\d{1,2}:\d{2}(?::\d{2})?)?)/)?.[1]?.replace(/\s+/g, ' ') || '';
          if (!title || title.length > 120 || (!status && !deadline) || title === status ||
              /^(作业列表|我的作业|截止|提交时间|作业状态)/.test(title)) continue;
          const item = {title, status, deadline};
          const link = row.querySelector('a[href*="work" i]');
          let id = row.getAttribute?.('data-workid') || row.getAttribute?.('workid');
          if (link?.href) try {
            const u = new URL(link.href, doc.baseURI);
            if (u.protocol === 'https:' && !u.port && !u.username && !u.password &&
                /(^|\.)chaoxing\.com$/i.test(u.hostname) && /work/i.test(u.pathname) &&
                !/exam|score|grade|submit|delete|save|start|answer|commit|publish|remove/i.test(u.pathname)) {
              item.link = u.href;
              id = id || u.searchParams.get('workId') || u.searchParams.get('workid');
            }
          } catch (_) {}
          if (/^\d{1,32}$/.test(id)) item.sourceId = id;
          const key = item.sourceId || title + '\n' + deadline;
          if (!seen.has(key)) result.push(item);
          seen.add(key);
        }
        for (const frame of doc.querySelectorAll('iframe')) {
          if (!visible(frame)) continue;
          try { if (frame.contentDocument) read(frame.contentDocument, depth + 1); } catch (_) {}
        }
      }
      read(document, 0);
      return JSON.stringify(result);
    })()
""".trimIndent()

/** 跨域框架通过网页已提供的列表链接打开，不读取其内部文档。 */
val openChaoxingHomework = """
    (() => {
      const allowed = u => u.protocol === 'https:' && !u.port && !u.username && !u.password &&
          /(^|\.)chaoxing\.com$/i.test(u.hostname) && !/exam|score|grade|testpaper/i.test(u.pathname);
      const work = p => /\/(?:work|homework|assignment)(?:\/|$)/i.test(p);
      if (!allowed(location)) return 'unavailable';
      const visible = el => el.getClientRects().length &&
          el.ownerDocument.defaultView.getComputedStyle(el).visibility !== 'hidden';
      const frames = new Set(), links = new Set();
      let ready = false;
      function visit(doc, depth) {
        if (depth > 3 || !allowed(doc.location) || /考试|成绩|试卷|测验/.test(doc.title)) return;
        if (work(doc.location.pathname) || /作业列表|我的作业|课程作业/.test(doc.title)) ready = true;
        for (const frame of doc.querySelectorAll('iframe[src]')) {
          if (!visible(frame)) continue;
          try {
            if (frame.contentDocument) {
              visit(frame.contentDocument, depth + 1);
            } else {
              const u = new URL(frame.src, doc.baseURI);
              if (allowed(u) && work(u.pathname) && /\/(?:list|getAllWork|workList|studentWorkList|student-work)(?:[./]|$)/i.test(u.pathname)) {
                frames.add(u.href);
              }
            }
          } catch (_) {}
        }
        for (const link of doc.querySelectorAll('a,button,[role="tab"],[role="button"],[role="menuitem"],li,[onclick],.menu-item,.nav-item')) {
          if (!visible(link) || link.closest('form') || link.disabled) continue;
          const label = link.innerText.replace(/\s+/g,'');
          if (!/^(?:我的作业|课程作业|作业列表|作业)(?:[（(]?\d+[）)]?)?$/.test(label)) continue;
          const a = link.closest('a[href]') || link.querySelector('a[href]');
          if (a && !/^javascript:/i.test(a.href) && !allowed(new URL(a.href, doc.baseURI))) continue;
          links.add(a || link);
        }
      }
      visit(document, 0);
      if (frames.size === 1) {
        location.assign([...frames][0]);
        return 'opening';
      }
      if (ready) return 'ready';
      const entries = [...links].filter(l => ![...links].some(o => l !== o && l.contains(o)));
      if (frames.size || entries.length !== 1) return 'choose';
      entries[0].click();
      return 'opening';
    })()
""".trimIndent()
