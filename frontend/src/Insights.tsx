import { useState } from 'react'

type Recommendation = { kategori: string; baslik: string; aciklama: string }
type Insight = {
  ozet: string
  onemli_degisiklikler: string[]
  oneriler: Recommendation[]
}

function Insights({ month }: { month: string }) {
  const [insight, setInsight] = useState<Insight | null>(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  async function generate() {
    setLoading(true)
    setError('')
    try {
      const res = await fetch(`/api/insights?period=${month}-01`, { method: 'POST' })
      const data = await res.json().catch(() => null)
      if (!res.ok) {
        setError(data?.message || 'Öneri üretilemedi.')
        return
      }
      setInsight(data as Insight)
    } catch {
      setError('Öneri üretilemedi. Backend çalışıyor mu?')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="insights">
      <div className="insights-header">
        <h3>Yapay zeka önerileri</h3>
        <button className="primary" onClick={generate} disabled={loading}>
          {loading ? 'Hazırlanıyor...' : insight ? 'Yeniden üret' : 'Öneri üret'}
        </button>
      </div>

      {error && <div className="error">{error}</div>}

      {insight && (
        <>
          <p className="insight-summary">{insight.ozet}</p>

          <h4>Öne çıkan değişiklikler</h4>
          <ul>
            {insight.onemli_degisiklikler.map((item, i) => (
              <li key={i}>{item}</li>
            ))}
          </ul>

          <h4>Öneriler</h4>
          <div className="recs">
            {insight.oneriler.map((r, i) => (
              <div className="rec" key={i}>
                <div className="rec-category">{r.kategori}</div>
                <div className="rec-title">{r.baslik}</div>
                <div>{r.aciklama}</div>
              </div>
            ))}
          </div>
        </>
      )}
    </div>
  )
}

export default Insights