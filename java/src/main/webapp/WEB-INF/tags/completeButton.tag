<%-- "Done" button for a task. returnTo = the page to come back to afterwards.
     homework = true: homework is finished on its own page (photos + AI check), so link there instead. --%>
<%@ tag body-content="empty" pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="sg" uri="/WEB-INF/sg.tld" %>
<%@ attribute name="id" required="true" type="java.lang.Integer" %>
<%@ attribute name="returnTo" required="true" %>
<%@ attribute name="homework" type="java.lang.Boolean" %>
<c:choose>
  <c:when test="${homework}">
    <a href="${pageContext.request.contextPath}/homework?id=${id}" class="btn">${sg:icon('check', 2, '')} Check homework</a>
  </c:when>
  <c:otherwise>
    <form method="post" action="${pageContext.request.contextPath}/tasks/complete">
      <input type="hidden" name="id" value="${id}">
      <input type="hidden" name="returnTo" value="<c:out value='${returnTo}' />">
      <button class="btn">${sg:icon('check', 2, '')} Done</button>
    </form>
  </c:otherwise>
</c:choose>
