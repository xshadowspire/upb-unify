import { Fragment } from "react";
import { ms, percent, postsLabel, times } from "../lib/format";
import { bestForm } from "../lib/verdict";
import type { Measurement, Volume } from "../types";

interface Bar {
  label: string;
  value: number;
  tone: "base" | "index" | "variant" | "wrong";
}

const SOURCE = {
  index: "doar cu indecșii propuși",
  rewrite: "din rescrierea modelului",
  both: "din rescriere și indecși",
};

/** Timpii pe un volum, cu banda de zgomot a originalului: o bară care se termină în ea nu e mai rapidă cu adevărat. */
export function Timings({ m, volume, gain, real }: { m: Measurement; volume: Volume; gain?: number; real: boolean }) {
  const differ = !(m.accepted ?? m.rows_match);
  const candidates: { label: string; value?: number | null; tone: Bar["tone"] }[] = [
    { label: "Original", value: m.original_ms, tone: "base" },
    { label: "Original, cu indecșii propuși", value: m.original_idx_ms, tone: "index" },
    { label: differ ? "Propunerea (respinsă)" : "Propunerea", value: m.variant_ms, tone: differ ? "wrong" : "variant" },
    { label: "Propunerea, cu indecșii propuși", value: m.variant_idx_ms, tone: "variant" },
  ];
  const bars = candidates.filter((bar): bar is Bar => bar.value != null);
  const original = m.original_ms ?? 0;
  const noise = m.noise ?? 0;
  // Aceeași regulă ca verdictul (câștig > 1 + noise): un timp mai mare decât original / (1 + noise) e încă zgomot.
  const low = original / (1 + noise);
  const high = original;
  const scale = Math.max(high, ...bars.map((bar) => bar.value));
  const at = (value: number) => `${(value / scale) * 100}%`;
  const best = bestForm(m);

  return (
    <section className="timings" aria-labelledby="timings-title">
      <h2 id="timings-title">Timpi pe {postsLabel(volume)}</h2>
      <p className="gain-line">
        {real && gain != null && best
          ? `De ${times(gain)} mai rapidă, ${SOURCE[best]}.`
          : "Niciun câștig peste zgomotul măsurării."}
      </p>
      <div className="bars" style={{ gridTemplateRows: `repeat(${bars.length}, auto)` }}>
        <div className="noise" style={{ gridRow: `1 / span ${bars.length}` }} aria-hidden="true">
          <div className="band" style={{ left: at(low), width: `calc(${at(high)} - ${at(low)})` }} />
        </div>
        {bars.map((bar, i) => (
          <Fragment key={bar.label}>
            <span className="bar-label" style={{ gridRow: i + 1 }}>
              {bar.label}
            </span>
            <span className="bar-track" style={{ gridRow: i + 1 }}>
              <span className={`bar ${bar.tone}`} style={{ width: at(bar.value) }} />
            </span>
            <span className="bar-value" style={{ gridRow: i + 1 }}>
              {ms(bar.value)}
            </span>
          </Fragment>
        ))}
      </div>
      <p className="note">
        Mediana a 5 rulări, planificare plus execuție. Banda gri vine din zgomotul originalului (rulările lui diferă cu
        până la {percent(noise)}): o bară care se termină în ea sau la dreapta ei nu e mai rapidă cu adevărat.
        {m.index_error && ` Indecșii n-au putut fi creați: ${m.index_error}`}
      </p>
    </section>
  );
}
