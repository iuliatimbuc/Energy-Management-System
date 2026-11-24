// Grafic cu bare: OX = ora (0-23), OY = energia consumata in acea ora (kWh)
export default function ConsumptionChart({ data }) {
    const W = 760;
    const H = 320;
    const pad = { left: 56, right: 12, top: 16, bottom: 44 };
    const plotW = W - pad.left - pad.right;
    const plotH = H - pad.top - pad.bottom;

    const maxValue = Math.max(...data.map((d) => d.energy), 0);
    const yMax = maxValue > 0 ? Math.ceil(maxValue * 1.15 * 10) / 10 : 1;   // putin spatiu deasupra
    const ticks = [0, 0.25, 0.5, 0.75, 1].map((t) => +(yMax * t).toFixed(2));

    const slot = plotW / 24;
    const barW = slot * 0.7;
    const y = (v) => pad.top + plotH - (v / yMax) * plotH;

    return (
        <svg viewBox={`0 0 ${W} ${H}`} className="chart" role="img" aria-label="Hourly energy consumption">
            {/* axa Y: linii de ghidaj + valori */}
            {ticks.map((t) => (
                <g key={t}>
                    <line x1={pad.left} x2={W - pad.right} y1={y(t)} y2={y(t)} className="chart-grid" />
                    <text x={pad.left - 8} y={y(t) + 4} textAnchor="end" className="chart-label">
                        {t}
                    </text>
                </g>
            ))}
            <text x={14} y={pad.top + plotH / 2} transform={`rotate(-90 14 ${pad.top + plotH / 2})`}
                  textAnchor="middle" className="chart-axis">
                kWh
            </text>

            {/* barele */}
            {data.map((d) => {
                const x = pad.left + d.hour * slot + (slot - barW) / 2;
                const h = (d.energy / yMax) * plotH;
                return (
                    <g key={d.hour}>
                        <rect x={x} y={pad.top + plotH - h} width={barW} height={h} rx="2" className="chart-bar">
                            <title>{`${String(d.hour).padStart(2, '0')}:00 – ${d.energy} kWh`}</title>
                        </rect>
                        {/* axa X: ora */}
                        <text x={x + barW / 2} y={H - pad.bottom + 16} textAnchor="middle" className="chart-label">
                            {d.hour}
                        </text>
                    </g>
                );
            })}
            <line x1={pad.left} x2={W - pad.right} y1={pad.top + plotH} y2={pad.top + plotH} className="chart-axis-line" />
            <text x={pad.left + plotW / 2} y={H - 6} textAnchor="middle" className="chart-axis">
                Ora
            </text>
        </svg>
    );
}