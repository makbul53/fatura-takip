import { useEffect, useState, type FormEvent } from 'react'

import Summary from './Summary'

type Bill = {
  id: number
  category: string
  provider: string | null
  amount: number
  consumption: number | null
  unit: string | null
  period: string
  dueDate: string | null
}

const CATEGORIES = [
  { name: 'Elektrik', unit: 'kWh' },
  { name: 'Doğalgaz', unit: 'm³' },
  { name: 'Su', unit: 'm³' },
  { name: 'İnternet', unit: '' },
  { name: 'Cep Telefonu', unit: '' },
  { name: 'Kira', unit: '' },
  { name: 'Aidat', unit: '' },
]

const money = new Intl.NumberFormat('tr-TR', { style: 'currency', currency: 'TRY' })

function currentMonth() {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
}

function formatPeriod(period: string) {
  return new Date(period + 'T00:00:00').toLocaleDateString('tr-TR', {
    month: 'long',
    year: 'numeric',
  })
}

function formatDate(date: string | null) {
  return date ? new Date(date + 'T00:00:00').toLocaleDateString('tr-TR') : '-'
}

function App() {
  const [bills, setBills] = useState<Bill[]>([])
  const [error, setError] = useState('')

  const [category, setCategory] = useState('Elektrik')
  const [provider, setProvider] = useState('')
  const [amount, setAmount] = useState('')
  const [consumption, setConsumption] = useState('')
  const [month, setMonth] = useState(currentMonth())
  const [dueDate, setDueDate] = useState('')

  const unit = CATEGORIES.find((c) => c.name === category)?.unit ?? ''

  async function loadBills() {
    try {
      const res = await fetch('/api/bills')
      if (!res.ok) throw new Error()
      setBills(await res.json())
      setError('')
    } catch {
      setError('Faturalar yüklenemedi. Backend çalışıyor mu?')
    }
  }

  useEffect(() => {
    loadBills()
  }, [])

  async function handleSubmit(e: FormEvent) {
    e.preventDefault()
    const body = {
      category,
      provider: provider || null,
      amount: Number(amount),
      consumption: consumption ? Number(consumption) : null,
      unit: consumption && unit ? unit : null,
      period: month + '-01',
      dueDate: dueDate || null,
    }
    const res = await fetch('/api/bills', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body),
    })
    if (!res.ok) {
      setError('Fatura kaydedilemedi. Bilgileri kontrol et.')
      return
    }
    setProvider('')
    setAmount('')
    setConsumption('')
    setDueDate('')
    await loadBills()
  }

  async function handleDelete(id: number) {
    if (!confirm('Bu fatura silinsin mi?')) return
    await fetch(`/api/bills/${id}`, { method: 'DELETE' })
    await loadBills()
  }

  return (
    <>
      <h1>Fatura Takip</h1>

      {error && <div className="error">{error}</div>}
            <Summary refreshKey={bills} />

      <form className="card" onSubmit={handleSubmit}>
        <h2>Yeni fatura</h2>
        <div className="form-grid">
          <label>
            Kategori
            <select value={category} onChange={(e) => setCategory(e.target.value)}>
              {CATEGORIES.map((c) => (
                <option key={c.name} value={c.name}>{c.name}</option>
              ))}
            </select>
          </label>
          <label>
            Dönem (ay)
            <input type="month" value={month} onChange={(e) => setMonth(e.target.value)} required />
          </label>
          <label>
            Firma
            <input value={provider} onChange={(e) => setProvider(e.target.value)} />
          </label>
          <label>
            Tutar (₺)
            <input type="number" step="0.01" min="0" value={amount}
              onChange={(e) => setAmount(e.target.value)} required />
          </label>
          {unit && (
            <label>
              Tüketim ({unit})
              <input type="number" step="0.001" min="0" value={consumption}
                onChange={(e) => setConsumption(e.target.value)} />
            </label>
          )}
          <label>
            Son ödeme tarihi
            <input type="date" value={dueDate} onChange={(e) => setDueDate(e.target.value)} />
          </label>
        </div>
        <button className="primary" type="submit">Kaydet</button>
      </form>

      <div className="card">
        <h2>Faturalar</h2>
        {bills.length === 0 ? (
          <div className="empty">Henüz fatura yok.</div>
        ) : (
          <table>
            <thead>
              <tr>
                <th>Dönem</th>
                <th>Kategori</th>
                <th>Firma</th>
                <th className="num">Tutar</th>
                <th className="num">Tüketim</th>
                <th>Son ödeme</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              {bills.map((b) => (
                <tr key={b.id}>
                  <td>{formatPeriod(b.period)}</td>
                  <td>{b.category}</td>
                  <td>{b.provider ?? '-'}</td>
                  <td className="num">{money.format(b.amount)}</td>
                  <td className="num">
                    {b.consumption != null ? `${b.consumption} ${b.unit ?? ''}` : '-'}
                  </td>
                  <td>{formatDate(b.dueDate)}</td>
                  <td>
                    <button className="danger" onClick={() => handleDelete(b.id)}>Sil</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </>
  )
}

export default App