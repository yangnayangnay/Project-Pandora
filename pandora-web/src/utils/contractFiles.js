const maxSize = 5 * 1024 * 1024

export async function contractMediaType(file) {
  if (!file.size || file.size > maxSize) throw new Error('请选择不超过 5 MB 的 PDF、PNG 或 JPEG')
  const bytes = new Uint8Array(await file.slice(0, 8).arrayBuffer())
  if (new TextDecoder().decode(bytes.slice(0, 5)) === '%PDF-') return 'application/pdf'
  if ([137, 80, 78, 71, 13, 10, 26, 10].every((byte, index) => bytes[index] === byte)) return 'image/png'
  if (bytes[0] === 255 && bytes[1] === 216 && bytes[2] === 255) return 'image/jpeg'
  throw new Error('文件格式不符，请使用 PDF、PNG 或 JPEG')
}
