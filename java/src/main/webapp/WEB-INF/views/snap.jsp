<%-- Phone page opened from the QR code (SnapServlet). No login, no sidebar.
     Each photo is shrunk to ~1600 px JPEG here on the phone, then sent on its own. --%>
<%@ include file="/WEB-INF/views/_head.jspf" %>
<body class="min-h-screen">
<main class="mx-auto grid w-full max-w-[480px] gap-6 px-4 pt-8 pb-16">
  <img src="${ctx}/scene/logo.svg" alt="Solo Grinding" width="152" height="50" class="logo">
  <c:choose>
    <c:when test="${empty token}">
      <section class="panel">
        <div class="panel-head rose"><h1 class="m-0 text-base font-normal">Code expired</h1></div>
        <p class="m-0 py-2">This QR code doesn't work any more. Open the homework on your computer again and scan the new code.</p>
      </section>
    </c:when>
    <c:otherwise>
      <section class="panel">
        <div class="panel-head"><h1 class="m-0 text-base font-normal"><c:out value="${title}" /></h1></div>
        <div class="grid gap-4 py-2">
          <p class="m-0">Take a clear photo of each page of your homework. Hold the phone straight above the notebook, in good light.</p>
          <label class="btn justify-center" for="cam">Take a photo</label>
          <input id="cam" type="file" accept="image/*" capture="environment" hidden>
          <label class="btn-sec justify-center" for="pick">Choose from gallery</label>
          <input id="pick" type="file" accept="image/*" multiple hidden>
          <p id="status" class="m-0" role="status" aria-live="polite"></p>
          <p class="muted m-0">Up to ${maxPhotos} photos. They show up on your computer by themselves.</p>
        </div>
      </section>
    </c:otherwise>
  </c:choose>
</main>
<c:if test="${not empty token}">
<script>
(() => {
  const MAX_SIDE = 1600, status = document.getElementById("status");
  let sent = 0;

  // Draw the photo smaller on a canvas and export it as JPEG (~300 KB instead of 3-5 MB).
  async function shrink(file) {
    const img = await createImageBitmap(file); // applies the camera's rotation (EXIF)
    const scale = Math.min(1, MAX_SIDE / Math.max(img.width, img.height));
    const canvas = document.createElement("canvas");
    canvas.width = Math.round(img.width * scale);
    canvas.height = Math.round(img.height * scale);
    canvas.getContext("2d").drawImage(img, 0, 0, canvas.width, canvas.height);
    return new Promise((ok) => canvas.toBlob(ok, "image/jpeg", 0.85));
  }

  async function send(files) {
    for (const file of files) {
      status.textContent = "Sending photo " + (sent + 1) + "…";
      try {
        const res = await fetch(location.pathname, { method: "POST", headers: { "Content-Type": "image/jpeg" }, body: await shrink(file) });
        if (!res.ok) { status.textContent = await res.text(); return; }
        sent++;
        status.textContent = sent + (sent === 1 ? " photo sent ✓" : " photos sent ✓") + ". Take another or go back to your computer.";
      } catch (e) {
        status.textContent = "Couldn't send the photo. Check that the phone is on the same Wi-Fi as the computer and try again.";
        return;
      }
    }
  }

  for (const id of ["cam", "pick"]) {
    const input = document.getElementById(id);
    input.addEventListener("change", async () => { await send([...input.files]); input.value = ""; });
  }
})();
</script>
</c:if>
</body>
</html>
