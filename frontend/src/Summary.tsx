import { useEffect, useState } from 'react'
import Insights from './Insights'

type CategorySummary = {
  category: string
  unit: string | null
  amount: number
  previousAmount: number
  difference: number
  differencePercent: number | null
  consumption: number | null
  previousConsumption: number | null
  unitPrice: number | null
  previousUnitPrice: number | null
}

type SummaryResponse = {
  period: string
  previousPeriod: string
  total: number
  previousTotal: number
  difference: number
  differencePercent: number | null
  categories: CategorySummary[]
}

const money = new Intl.NumberFormat('tr-TR', { style: 'currency', currency: 'TRY' })
const number = new Intl.NumberFormat('tr-TR', { maximumFractionDigits: 3 })

function currentMonth() {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
}

function formatMonth(date: string) {
  return new Date(date + 'T00:00:00').toLocaleDateString('tr-TR', {
    month: 'long',
    year: 'numeric',
  })
}

// Artış kırmızı, azalma yeşil gösterilir (faturada artış kötüdür)
function Change({ diff, percent }: { diff: number; percent: number | null }) {
  if (diff === 0) return <span className="muted">değişmedi</span>
  const up = diff > 0
  const sign = up ? '+' : '−'
  return (
    <span className={up ? 'up' : 'down'}>
      {sign}
      {money.format(Math.abs(diff))}
      {percent != null && ` (${sign}%${Math.abs(percent).toLocaleString('tr-TR')})`}
    </span>
  )
}

function Summary({ refreshKey }: { refreshKey: unknown }) {
  const [month, setMonth] = useState(currentMonth())
  const [summary, setSummary] = useState<SummaryResponse | null>(null)
  const [error, setError] = useState('')

  useEffect(() => {
    let cancelled = false
    fetch(`/api/summary?period=${month}-01`)
      .then((res) => {
        if (!res.ok) throw new Error()
        return res.json()
      })
      .then((data: SummaryResponse) => {
        if (!cancelled) {
          setSummary(data)
          setError('')
        }
      })
      .catch(() => {
        if (!cancelled) setError('Özet yüklenemedi.')
      })
    return () => {
      cancelled = true
    }
  }, [month, refreshKey])

  return (
    <div className="card">
      <div className="card-header">
        <h2>Aylık özet</h2>
        <input type="month" value={month} onChange={(e) => setMonth(e.target.value)} />
      </div>

      {error && <div className="error">{error}</div>}

      {summary && (
        <>
          <div className="stats">
            <div>
              <div className="muted">Bu ay toplam</div>
              <div className="big">{money.format(summary.total)}</div>
            </div>
            <div>
              <div className="muted">Geçen ay ({formatMonth(summary.previousPeriod)})</div>
              <div className="big">{money.format(summary.previousTotal)}</div>
            </div>
            <div>
              <div className="muted">Değişim</div>
              <div className="big">
                <Change diff={summary.difference} percent={summary.differencePercent} />
              </div>
            </div>
          </div>

          {summary.categories.length === 0 ? (
            <div className="empty">Bu ay ve geçen ay için fatura yok.</div>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Kategori</th>
                  <th className="num">Bu ay</th>
                  <th className="num">Geçen ay</th>
                  <th className="num">Değişim</th>
                  <th className="num">Tüketim</th>
                  <th className="num">Birim fiyat</th>
                </tr>
              </thead>
              <tbody>
                {summary.categories.map((c) => (
                  <tr key={c.category}>
                    <td>{c.category}</td>
                    <td className="num">{money.format(c.amount)}</td>
                    <td className="num">{money.format(c.previousAmount)}</td>
                    <td className="num">
                      <Change diff={c.difference} percent={c.differencePercent} />
                    </td>
                    <td className="num">
                      {c.consumption != null ? (
                        <>
                          {number.format(c.consumption)} {c.unit}
                          {c.previousConsumption != null && (
                            <div className="muted">
                              geçen ay: {number.format(c.previousConsumption)}
                            </div>
                          )}
                        </>
                      ) : (
                        '-'
                      )}
                    </td>
                    <td className="num">
                      {c.unitPrice != null ? (
                        <>
                          {money.format(c.unitPrice)}/{c.unit}
                          {c.previousUnitPrice != null && (
                            <div className="muted">
                              geçen ay: {money.format(c.previousUnitPrice)}
                            </div>
                          )}
                        </>
                      ) : (
                        '-'
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
                        </table>
          )}

          {summary.categories.length > 0 && <Insights key={month} month={month} />}
        </>
      )}
    </div>
  )
}

export default Summary