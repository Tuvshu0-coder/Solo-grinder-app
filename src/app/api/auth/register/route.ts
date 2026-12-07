import { registerWith } from "@/lib/auth";
import { crossSite, seeOther, str } from "../shared";

export async function POST(req: Request) {
  if (crossSite(req)) return new Response("Forbidden", { status: 403 });
  const fd = await req.formData();
  return seeOther(await registerWith(str(fd, "username"), str(fd, "password")));
}
