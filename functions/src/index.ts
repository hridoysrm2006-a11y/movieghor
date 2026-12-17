import { createHmac } from "node:crypto";
import { initializeApp } from "firebase-admin/app";
import { FieldValue, getFirestore } from "firebase-admin/firestore";
import { defineSecret } from "firebase-functions/params";
import { HttpsError, onCall } from "firebase-functions/v2/https";

initializeApp();
const db = getFirestore();
const geminiApiKey = defineSecret("GEMINI_API_KEY");
const REGION = "us-central1";
const REACTIONS = ["like", "care", "love", "haha", "angry"] as const;

function ipHash(ip: string, secret: string): string { return createHmac("sha256", secret).update(ip).digest("hex"); }

async function moderatePost(text: string, apiKey: string): Promise<{ allowed: boolean; reason: string }> {
  const response = await fetch(`https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${apiKey}`, {
    method: "POST", headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      contents: [{ role: "user", parts: [{ text:
        "You moderate a general-audience movie community. Reject explicit sexual content, pornography, nudity, sexual solicitation, hate, targeted harassment, threats, graphic gore, illegal promotion, scams, spam, and clearly abusive obscene content. Allow ordinary discussion, criticism, jokes, and non-explicit romance. Return ONLY JSON {\"allowed\":true|false,\"reason\":\"short reason\"}.\nPOST:\n" + text
      }] }],
      generationConfig: { temperature: 0, responseMimeType: "application/json" },
      safetySettings: [
        { category: "HARM_CATEGORY_SEXUALLY_EXPLICIT", threshold: "BLOCK_LOW_AND_ABOVE" },
        { category: "HARM_CATEGORY_HATE_SPEECH", threshold: "BLOCK_LOW_AND_ABOVE" },
        { category: "HARM_CATEGORY_HARASSMENT", threshold: "BLOCK_LOW_AND_ABOVE" },
        { category: "HARM_CATEGORY_DANGEROUS_CONTENT", threshold: "BLOCK_LOW_AND_ABOVE" }
      ]
    })
  });
  if (!response.ok) throw new HttpsError("unavailable", "Safety check is temporarily unavailable. Please try again.");
  const data = await response.json() as any;
  if (data.promptFeedback?.blockReason) return { allowed: false, reason: "Gemini safety filter blocked this content" };
  const raw = data.candidates?.[0]?.content?.parts?.[0]?.text;
  if (!raw) throw new HttpsError("unavailable", "Safety check did not return a result.");
  try { const parsed = JSON.parse(raw); return { allowed: parsed.allowed === true, reason: String(parsed.reason ?? "Community guidelines") }; }
  catch { throw new HttpsError("unavailable", "Safety check could not verify this post."); }
}

export const createAnonymousPost = onCall({ region: REGION, secrets: [geminiApiKey] }, async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "Anonymous sign-in required.");
  const text = typeof request.data?.text === "string" ? request.data.text.trim() : "";
  if (!text || text.length > 1000) throw new HttpsError("invalid-argument", "Post must be between 1 and 1000 characters.");
  const hash = ipHash(request.rawRequest.ip ?? "unknown", geminiApiKey.value());
  const restrictionRef = db.collection("community_ip_restrictions").doc(hash);
  const restriction = await restrictionRef.get();
  const blockedUntil = restriction.get("blockedUntil")?.toDate?.() as Date | undefined;
  if (blockedUntil && blockedUntil.getTime() > Date.now()) throw new HttpsError("permission-denied", "Posting is restricted for this network for 7 days.");
  const result = await moderatePost(text, geminiApiKey.value());
  if (!result.allowed) {
    const until = new Date(Date.now() + 7 * 24 * 60 * 60 * 1000);
    await restrictionRef.set({ blockedUntil: until, reason: result.reason, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
    throw new HttpsError("permission-denied", "This post violates Community Guidelines. Posting from this network is restricted for 7 days.");
  }
  const ref = await db.collection("community_posts").add({
    text, createdAt: FieldValue.serverTimestamp(),
    reactionCounts: { like: 0, care: 0, love: 0, haha: 0, angry: 0 }
  });
  return { ok: true, postId: ref.id };
});

export const setPostReaction = onCall({ region: REGION }, async (request) => {
  if (!request.auth) throw new HttpsError("unauthenticated", "Anonymous sign-in required.");
  const postId = String(request.data?.postId ?? "");
  const type = request.data?.type === null ? null : String(request.data?.type ?? "");
  if (!postId || (type !== null && !REACTIONS.includes(type as any))) throw new HttpsError("invalid-argument", "Invalid post or reaction.");
  const uid = request.auth.uid;
  const postRef = db.collection("community_posts").doc(postId);
  const reactionRef = postRef.collection("reactions").doc(uid);
  await db.runTransaction(async (tx) => {
    const [post, previous] = await Promise.all([tx.get(postRef), tx.get(reactionRef)]);
    if (!post.exists) throw new HttpsError("not-found", "Post not found.");
    const oldType = previous.get("type") as string | undefined;
    const nextType = oldType === type ? null : type;
    const counts = { like: 0, care: 0, love: 0, haha: 0, angry: 0, ...(post.get("reactionCounts") ?? {}) } as Record<string, number>;
    if (oldType && oldType in counts) counts[oldType] = Math.max(0, counts[oldType] - 1);
    if (nextType) counts[nextType] = (counts[nextType] ?? 0) + 1;
    tx.update(postRef, { reactionCounts: counts });
    if (nextType) tx.set(reactionRef, { uid, type: nextType, updatedAt: FieldValue.serverTimestamp() }); else tx.delete(reactionRef);
  });
  return { ok: true };
});
