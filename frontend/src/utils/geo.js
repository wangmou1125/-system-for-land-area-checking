const R = 6378137
const MU = 666.6666667

export function parseCoordsText(text) {
  if (!text) return []
  const ring = []
  for (const line of String(text).replace(/；/g, ';').replace(/，/g, ',').split(/[;\n\r]+/)) {
    const s = line.trim().replace(/^\[|\]$/g, '')
    if (!s) continue
    const parts = s.split(/[,\s]+/)
    if (parts.length < 2) continue
    const lng = Number(parts[0])
    const lat = Number(parts[1])
    if (Number.isFinite(lng) && Number.isFinite(lat)) ring.push([lng, lat])
  }
  return ring
}

export function areaMu(ring) {
  if (!ring || ring.length < 3) return 0
  const r = ring[0][0] === ring[ring.length - 1][0] && ring[0][1] === ring[ring.length - 1][1]
    ? ring
    : [...ring, ring[0]]
  let sum = 0
  for (let i = 0; i < r.length - 1; i++) {
    const [x1, y1] = r[i]
    const [x2, y2] = r[i + 1]
    sum += ((x2 - x1) * Math.PI) / 180 * (2 + Math.sin((y1 * Math.PI) / 180) + Math.sin((y2 * Math.PI) / 180))
  }
  return Math.abs((sum * R * R) / 2) / MU
}

export function center(ring) {
  let minX = 999, maxX = -999, minY = 999, maxY = -999
  for (const [x, y] of ring) {
    minX = Math.min(minX, x); maxX = Math.max(maxX, x)
    minY = Math.min(minY, y); maxY = Math.max(maxY, y)
  }
  return [(minX + maxX) / 2, (minY + maxY) / 2]
}

export function ringToText(ring) {
  return (ring || []).map((p) => `${Number(p[0]).toFixed(8)},${Number(p[1]).toFixed(8)}`).join('\n')
}

export function geometryToRings(geometry) {
  if (!geometry) return []
  if (geometry.type === 'Polygon') return geometry.coordinates
  if (geometry.type === 'MultiPolygon') return geometry.coordinates.flat()
  return []
}

export function bboxOfPlots(plots) {
  let minX = 999, maxX = -999, minY = 999, maxY = -999
  for (const p of plots) {
    for (const ring of geometryToRings(p.geometry)) {
      for (const [x, y] of ring) {
        minX = Math.min(minX, x); maxX = Math.max(maxX, x)
        minY = Math.min(minY, y); maxY = Math.max(maxY, y)
      }
    }
  }
  if (minX === 999) return null
  return [[minY, minX], [maxY, maxX]]
}
