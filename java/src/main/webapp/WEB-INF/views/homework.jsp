<%-- Homework: photos from the phone (QR code), the AI check that unlocks "Done" (with the quiz inside it).
     HomeworkServlet sets ${task}, ${photoIds}, ${verified}, ${reason}, ${quiz}, ${quizScore},
     and while photos can still be added: ${token}, ${phoneUrl}, ${qrSvg}. --%>
<%@ include file="/WEB-INF/views/_top.jspf" %>
<ui:pageTitle title="${task.title}" sub="Homework · ${task.subjectName}. Photograph your notebook, get it verified, then finish the task." />
<ui:flash />

<div class="grid grid-cols-1 items-start gap-8 lg:grid-cols-[minmax(0,1fr)_340px]">
  <div class="grid min-w-0 gap-8">
    <%-- ---------- photos ---------- --%>
    <section class="panel" aria-label="Photos">
      <div class="panel-head"><h2 class="m-0 text-base font-normal">Photos</h2><span>${photoIds.size()} / ${maxPhotos}</span></div>
      <div id="hw-photos" data-count="${photoIds.size()}" data-token="${token}">
        <c:choose>
          <c:when test="${empty photoIds}">
            <p class="muted m-0 py-2">No photos yet. Scan the QR code with your phone and take a photo of each page.</p>
          </c:when>
          <c:otherwise>
            <ul class="m-0 grid list-none grid-cols-2 gap-4 p-0 sm:grid-cols-3">
              <c:forEach var="pid" items="${photoIds}" varStatus="s">
                <li class="grid gap-2">
                  <a href="${ctx}/homework/photo?id=${pid}" target="_blank" rel="noopener">
                    <img src="${ctx}/homework/photo?id=${pid}" alt="Page ${s.count}" class="block aspect-[3/4] w-full object-cover" loading="lazy">
                  </a>
                  <c:if test="${not verified and not task.done}">
                    <form method="post" action="${ctx}/homework/delete-photo">
                      <input type="hidden" name="id" value="${task.id}">
                      <input type="hidden" name="photoId" value="${pid}">
                      <button class="btn-sec w-full">Remove</button>
                    </form>
                  </c:if>
                </li>
              </c:forEach>
            </ul>
          </c:otherwise>
        </c:choose>
      </div>
    </section>

    <%-- ---------- AI check ---------- --%>
    <section class="panel" aria-label="Check">
      <div class="panel-head ${verified ? 'mint' : ''}"><h2 class="m-0 text-base font-normal">${verified ? 'Verified ✓' : 'AI check'}</h2></div>
      <c:choose>
        <c:when test="${verified}">
          <div class="grid gap-4 py-2">
            <p class="m-0"><c:out value="${reason}" /></p>
            <c:choose>
              <c:when test="${task.done}"><p class="muted m-0">This task is done. +${task.xpEarned} XP</p></c:when>
              <c:otherwise><div><ui:completeButton id="${task.id}" returnTo="/homework?id=${task.id}" /></div></c:otherwise>
            </c:choose>
            <%-- the quiz lives here: it only opens once the homework is verified --%>
            <div id="quiz" class="grid gap-4 border-t-2 border-dashed pt-4">
              <div class="flex flex-wrap items-baseline justify-between gap-2"><h3 class="m-0 text-base">Quiz</h3><span class="muted">+${quizXp} XP per right answer</span></div>
              <c:choose>
                <c:when test="${quizScore != null}">
                  <p class="m-0 py-2">You got <strong>${quizScore} / ${quiz.size()}</strong> right. The quiz can be taken once.</p>
                </c:when>
                <c:when test="${not empty quiz}">
                  <form method="post" action="${ctx}/homework/quiz/answer" class="grid gap-6 py-2">
                    <input type="hidden" name="id" value="${task.id}">
                    <c:forEach var="q" items="${quiz}" varStatus="s">
                      <fieldset class="m-0 grid gap-2 border-0 p-0">
                        <legend class="mb-2 font-bold">${s.count}. <c:out value="${q.question}" /></legend>
                        <c:forEach var="o" items="${q.options}" varStatus="os">
                          <label class="flex items-start gap-2">
                            <input type="radio" name="a${s.index}" value="${os.index}" required>
                            <span><c:out value="${o}" /></span>
                          </label>
                        </c:forEach>
                      </fieldset>
                    </c:forEach>
                    <p class="muted m-0">One try only. Check your answers before you send them.</p>
                    <div><button class="btn">Send answers</button></div>
                  </form>
                </c:when>
                <c:otherwise>
                  <div class="grid gap-4 py-2">
                    <p class="m-0">A short quiz about this homework: ${quizSize} easy questions, one try.</p>
                    <form method="post" action="${ctx}/homework/quiz" data-busy="Making your quiz…">
                      <input type="hidden" name="id" value="${task.id}">
                      <button class="btn">Make my quiz</button>
                    </form>
                  </div>
                </c:otherwise>
              </c:choose>
            </div>
          </div>
        </c:when>
        <c:otherwise>
          <div class="grid gap-4 py-2">
            <c:if test="${not empty reason}"><p class="m-0 text-rose-dark">Last check: <c:out value="${reason}" /></p></c:if>
            <p class="muted m-0">When all your pages are here, the AI checks that the homework is finished. Only then can you mark the task done.</p>
            <form method="post" action="${ctx}/homework/check" data-busy="Checking…">
              <input type="hidden" name="id" value="${task.id}">
              <button class="btn" ${empty photoIds ? 'disabled' : ''}>${sg:icon('check', 2, '')} Check my homework</button>
            </form>
          </div>
        </c:otherwise>
      </c:choose>
    </section>

  </div>

  <%-- ---------- QR for the phone ---------- --%>
  <c:if test="${not empty qrSvg}">
    <aside class="panel lg:sticky lg:top-8" aria-label="Send photos from your phone">
      <div class="panel-head"><h2 class="m-0 text-base font-normal">Send from your phone</h2></div>
      <div class="grid gap-4 py-2">
        <div class="mx-auto w-full max-w-[240px]">${qrSvg}</div>
        <ol class="m-0 grid gap-1 pl-5">
          <li>Connect your phone to the same Wi-Fi as this computer.</li>
          <li>Scan the code with the phone's camera.</li>
          <li>Take a photo of each page. They appear here by themselves.</li>
        </ol>
        <p class="muted m-0 break-all">Or open <c:out value="${phoneUrl}" /> on the phone. This code works for ${linkMinutes} minutes; reload the page for a new one.</p>
      </div>
    </aside>
  </c:if>
</div>

<script>
(() => {
  // Long AI calls: show that something is happening and stop a second click.
  document.querySelectorAll("form[data-busy]").forEach((f) => f.addEventListener("submit", () => {
    const b = f.querySelector("button");
    setTimeout(() => { b.disabled = true; b.textContent = f.dataset.busy; }); // after the form is sent
  }));

  // While the QR code is shown, check every 2 s whether the phone sent a photo, then refresh.
  const box = document.getElementById("hw-photos");
  if (!box || !box.dataset.token) return;
  const self = "${ctx}/homework?id=${task.id}";
  const timer = setInterval(async () => {
    if (!document.contains(box)) return clearInterval(timer); // left the page (soft navigation)
    if (document.hidden) return;
    try {
      const res = await fetch("${ctx}/snap/" + box.dataset.token + "/count", { cache: "no-store" });
      if (!res.ok) return clearInterval(timer); // code expired
      if ((await res.text()).trim() !== box.dataset.count) {
        clearInterval(timer);
        (window.sgNavigate || ((u) => location.assign(u)))(self); // sgNavigate keeps a running Pomodoro alive
      }
    } catch (e) { /* offline for a moment: try again next tick */ }
  }, 2000);
})();
</script>
<%@ include file="/WEB-INF/views/_bottom.jspf" %>
