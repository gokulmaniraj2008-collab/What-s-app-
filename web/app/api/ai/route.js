export const runtime = "nodejs";

const languageNames = {
  AUTO: "the language used by the customer",
  ENGLISH: "English",
  TAMIL: "Tamil",
  TANGLISH: "Tanglish (Tamil written in Latin letters, naturally mixed with English)",
};

export async function POST(request) {
  try {
    const apiKey = process.env.GEMINI_API_KEY;
    if (!apiKey) {
      return Response.json(
        { error: "Gemini is not configured yet. Add GEMINI_API_KEY in Vercel Environment Variables." },
        { status: 503 }
      );
    }

    const body = await request.json();
    const message = typeof body.message === "string" ? body.message.trim() : "";
    const language = languageNames[body.language] ? body.language : "AUTO";
    const tone = ["FRIENDLY", "PROFESSIONAL", "CONCISE"].includes(body.tone) ? body.tone : "FRIENDLY";
    const businessContext = typeof body.businessContext === "string" ? body.businessContext.slice(0, 5000) : "";
    const knowledge = typeof body.knowledge === "string" ? body.knowledge.slice(0, 8000) : "";

    if (!message || message.length > 6000) {
      return Response.json({ error: "Enter a message between 1 and 6,000 characters." }, { status: 400 });
    }

    const prompt = [
      "You are Relay Desk, a careful customer-support assistant.",
      "Never invent prices, stock, delivery promises, policies, or business facts. If information is missing, say so and ask a clarifying question.",
      `Reply in ${languageNames[language]}.`,
      `Use a ${tone.toLowerCase()} tone.`,
      businessContext ? `Business context:\n${businessContext}` : "",
      knowledge ? `Verified knowledge base:\n${knowledge}` : "",
      `User request:\n${message}`,
    ].filter(Boolean).join("\n\n");

    const model = process.env.GEMINI_MODEL || "gemini-2.5-flash";
    const response = await fetch(
      `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:generateContent?key=${encodeURIComponent(apiKey)}`,
      {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          contents: [{ role: "user", parts: [{ text: prompt }] }],
          generationConfig: { temperature: 0.4, maxOutputTokens: 700 },
        }),
        signal: AbortSignal.timeout(30000),
      }
    );

    const data = await response.json().catch(() => ({}));
    if (!response.ok) {
      return Response.json(
        { error: data.error?.message || "Gemini request failed. Check the server configuration." },
        { status: response.status === 429 ? 429 : 502 }
      );
    }

    const answer = data.candidates?.[0]?.content?.parts?.map((part) => part.text || "").join("").trim();
    if (!answer) return Response.json({ error: "Gemini returned an empty response." }, { status: 502 });
    return Response.json({ answer, model });
  } catch (error) {
    return Response.json(
      { error: error.name === "TimeoutError" ? "Gemini request timed out. Try again." : "Unable to generate a response right now." },
      { status: 500 }
    );
  }
}
