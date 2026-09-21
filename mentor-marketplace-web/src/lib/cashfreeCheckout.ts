import { load } from "@cashfreepayments/cashfree-js";

let cashfreePromise: Promise<Awaited<ReturnType<typeof load>> | null> | null = null;

/** Loads the official Cashfree web checkout SDK (no secrets on the client). */
export async function getCashfree(mode: "sandbox" | "production" | string) {
  if (!cashfreePromise) {
    cashfreePromise = load({
      mode: mode === "production" ? "production" : "sandbox",
    });
  }
  return cashfreePromise;
}

export async function openCashfreeCheckout(paymentSessionId: string, mode: string) {
  const cashfree = await getCashfree(mode);
  if (!cashfree) {
    throw new Error("Cashfree checkout is unavailable in this environment");
  }
  await cashfree.checkout({
    paymentSessionId,
    redirectTarget: "_self",
  });
}
