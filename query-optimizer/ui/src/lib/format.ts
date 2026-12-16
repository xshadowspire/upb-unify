const whole = new Intl.NumberFormat("ro-RO");

/** 10.000 / 100.000 / 1.000.000, pentru comutatorul de volum. */
export const count = (n: number) => whole.format(n);

/** „100.000 de postări”: toate volumele se termină în 00, deci cer „de”. */
export const postsLabel = (n: number) => `${whole.format(n)} de postări`;

/** Mai multe zecimale la timpii mici, unde contează. */
export function ms(value: number): string {
  const digits = value < 10 ? 2 : value < 100 ? 1 : 0;
  return `${new Intl.NumberFormat("ro-RO", { maximumFractionDigits: digits }).format(value)} ms`;
}

export const times = (value: number) =>
  `${new Intl.NumberFormat("ro-RO", { minimumFractionDigits: 1, maximumFractionDigits: 1 }).format(value)}×`;

export const percent = (value: number) => `${Math.round(value * 100)}%`;

/** Românește: un rând, 2–19 rânduri, 20 de rânduri (și orice număr terminat în 00 sau în 20–99). */
export function rowsLabel(n: number): string {
  if (n === 1) return "un rând";
  const last = n % 100;
  return `${whole.format(n)} ${n !== 0 && (last === 0 || last >= 20) ? "de " : ""}rânduri`;
}

export function when(iso: string | undefined): string {
  if (!iso) return "";
  return new Date(iso).toLocaleString("ro-RO", { day: "numeric", month: "long", hour: "2-digit", minute: "2-digit" });
}
