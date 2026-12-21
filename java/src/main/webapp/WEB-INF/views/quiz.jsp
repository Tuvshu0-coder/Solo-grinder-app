<%-- AI quiz: the open quiz (questions) or a finished one (results), the latest quizzes, and the
     "new quiz" form. QuizServlet never puts the right answers on the page before the quiz is sent in. --%>
<%@ include file="/WEB-INF/views/_top.jspf" %>
<div class="quiz-plain">
<ui:pageTitle title="AI Quiz" sub="Send a photo of your homework. The AI asks you 5 questions about it: ${xpPerRight} XP for every right answer." />
<ui:flash />

<div class="grid grid-cols-1 items-start gap-8 lg:grid-cols-[minmax(0,1fr)_360px]">
  <section class="min-w-0 grid gap-8" aria-label="Quiz">

    <c:if test="${not empty quiz and not quiz.done}">
      <form method="post" action="${ctx}/quiz/submit" class="panel">
        <div class="panel-head">
          <h2 class="m-0 text-base font-normal"><c:out value="${quiz.subjectName}" /> · <c:out value="${quiz.topic}" /></h2>
          <span>${quiz.total} questions</span>
        </div>
        <input type="hidden" name="id" value="${quiz.id}">
        <ol class="m-0 grid list-none gap-6 p-0">
          <c:forEach var="q" items="${quiz.questions}" varStatus="qs">
            <li>
              <fieldset class="m-0 grid gap-2 border-0 p-0">
                <legend class="mb-2 font-bold">${qs.count}. <c:out value="${q.question}" /></legend>
                <c:forEach var="o" items="${q.options}" varStatus="os">
                  <label class="flex items-start gap-3">
                    <input type="radio" name="a${qs.index}" value="${os.index}" required>
                    <span><c:out value="${o}" /></span>
                  </label>
                </c:forEach>
              </fieldset>
            </li>
          </c:forEach>
        </ol>
        <button class="btn mt-4">Send answers</button>
      </form>
    </c:if>

    <c:if test="${not empty quiz and quiz.done}">
      <section class="panel mint">
        <div class="panel-head mint">
          <h2 class="m-0 text-base font-normal"><c:out value="${quiz.subjectName}" /> · <c:out value="${quiz.topic}" /></h2>
          <span>${quiz.score}/${quiz.total} right · +${quiz.xpEarned} XP</span>
        </div>
        <ol class="m-0 grid list-none gap-6 p-0">
          <c:forEach var="q" items="${quiz.questions}" varStatus="qs">
            <c:set var="picked" value="${quiz.answers[qs.index]}" />
            <li class="grid gap-2">
              <p class="m-0 font-bold">${qs.count}. <c:out value="${q.question}" /></p>
              <ul class="m-0 grid list-none gap-2 p-0">
                <c:forEach var="o" items="${q.options}" varStatus="os">
                  <li class="flex flex-wrap items-center gap-3">
                    <c:choose>
                      <c:when test="${os.index == q.correctIndex}"><span class="badge badge-mint">${picked == os.index ? 'Your answer ✓' : 'Right answer'}</span></c:when>
                      <c:when test="${picked == os.index}"><span class="badge badge-rose">Your answer ✗</span></c:when>
                    </c:choose>
                    <span class="${os.index == q.correctIndex or picked == os.index ? '' : 'muted'}"><c:out value="${o}" /></span>
                  </li>
                </c:forEach>
              </ul>
              <c:if test="${picked < 0}"><p class="m-0 text-rose-dark">Not answered</p></c:if>
              <c:if test="${not empty q.explanation}"><p class="muted m-0"><c:out value="${q.explanation}" /></p></c:if>
            </li>
          </c:forEach>
        </ol>
        <a href="${ctx}/quiz" class="btn-sec mt-4">New quiz</a>
      </section>
    </c:if>

    <section class="panel">
      <div class="panel-head"><h2 class="m-0 text-base font-normal">Your latest quizzes</h2></div>
      <c:choose>
        <c:when test="${empty recent}"><p class="m-0">No quizzes yet. Make your first one with the form.</p></c:when>
        <c:otherwise>
          <ul class="m-0 grid list-none gap-3 p-0">
            <c:forEach var="r" items="${recent}">
              <li class="flex flex-wrap items-center justify-between gap-3">
                <a href="${ctx}/quiz?id=${r.id}" class="min-w-0 truncate"><c:out value="${r.subjectName}" /> · <c:out value="${r.topic}" /></a>
                <span class="muted">${sg:fmt(r.createdAt)} · ${r.done ? r.score += '/' += r.total += ', +' += r.xpEarned += ' XP' : 'not sent in yet'}</span>
              </li>
            </c:forEach>
          </ul>
        </c:otherwise>
      </c:choose>
    </section>
  </section>

  <aside class="panel lg:sticky lg:top-8" aria-label="New quiz">
    <div class="panel-head"><h2 class="m-0 text-base font-normal">New quiz</h2><span>${leftToday}/${perDay} left today</span></div>
    <c:choose>
      <c:when test="${empty subjects}">
        <div class="grid gap-3">
          <p class="m-0">Every quiz belongs to a subject. Add a subject first.</p>
          <a href="${ctx}/subjects" class="btn justify-self-start">Add a subject</a>
        </div>
      </c:when>
      <c:when test="${leftToday == 0}">
        <p class="m-0">You've made ${perDay} quizzes today. Come back tomorrow!</p>
      </c:when>
      <c:otherwise>
        <%-- multipart: the photo is sent as a file. The button turns into "please wait" while the AI works. --%>
        <form method="post" action="${ctx}/quiz/new" enctype="multipart/form-data" class="grid grid-cols-1 gap-4"
              onsubmit="var b=this.querySelector('button');b.disabled=true;b.textContent='The AI is writing your quiz…'">
          <div>
            <label class="label" for="q-subject">Subject</label>
            <select id="q-subject" name="subjectId" class="input" required>
              <c:forEach var="s" items="${subjects}"><option value="${s.id}" ${quiz.subjectId == s.id ? 'selected' : ''}><c:out value="${s.name}" /></option></c:forEach>
            </select>
          </div>
          <div>
            <label class="label" for="q-topic">Topic</label>
            <input id="q-topic" name="topic" class="input" placeholder="e.g. Quadratic equations" required maxlength="100">
          </div>
          <div>
            <label class="label" for="q-photo">Photo of your homework</label>
            <input id="q-photo" name="photo" type="file" class="input w-full" accept="image/jpeg,image/png,image/webp,image/heic,image/heif" required>
            <p class="muted m-0 mt-1">JPG, PNG, WEBP or HEIC, up to ${maxMb} MB. Don't show your name, phone number or other private details: the photo is sent to Google's AI.</p>
          </div>
          <button class="btn">Make my quiz</button>
        </form>
      </c:otherwise>
    </c:choose>
  </aside>
</div>
</div>
<%@ include file="/WEB-INF/views/_bottom.jspf" %>
