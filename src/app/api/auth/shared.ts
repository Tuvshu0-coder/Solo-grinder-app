/** 303 so the browser follows with a GET; a relative Location keeps it on whatever host it used. */
export function seeOther(path: string) {
  return new Response(null, { status: 303, headers: { Location: path } });
}

/** Rejects cross-site form posts (server actions did this check for us). */
export function crossSite(req: Request) {
  const origin = req.headers.get("origin");
  if (!origin) return false;
  try {
    return new URL(origin).host !== req.headers.get("host");
  } catch {
    return true;
  }
}

export function str(fd: FormData, key: string): string {
  return String(fd.get(key) ?? "").trim();
}
