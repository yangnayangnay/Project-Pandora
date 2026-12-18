import { getDocument, GlobalWorkerOptions } from 'pdfjs-dist/legacy/build/pdf.mjs'
import pdfWorkerPath from 'pdfjs-dist/legacy/build/pdf.worker.min.mjs?url'
import { createWorker, OEM } from 'tesseract.js'
import ocrWorkerPath from 'tesseract.js/dist/worker.min.js?url'
import ocrCorePath from 'tesseract.js-core/tesseract-core-lstm.wasm.js?url'
import { extractContractFields } from './contractFields.js'

GlobalWorkerOptions.workerSrc = pdfWorkerPath

export async function readContract(file, mediaType, signal) {
  let worker, pdf
  const readImage = async image => {
    signal.throwIfAborted()
    worker ??= await createWorker('chi_sim', OEM.LSTM_ONLY, {
      workerPath: ocrWorkerPath,
      workerBlobURL: false,
      corePath: ocrCorePath,
      langPath: `${import.meta.env.BASE_URL}contract-ocr`,
      cacheMethod: 'none'
    })
    signal.throwIfAborted()
    return (await worker.recognize(image)).data.text
  }
  try {
    if (mediaType !== 'application/pdf') return extractContractFields(await readImage(file))
    pdf = getDocument({ data: await file.arrayBuffer(), isEvalSupported: false })
    const doc = await pdf.promise
    const pages = []
    for (let index = 1; index <= doc.numPages; index++) {
      signal.throwIfAborted()
      const page = await doc.getPage(index)
      const { items } = await page.getTextContent()
      const searchable = items.map(item => item.str == null ? '' : item.str + (item.hasEOL ? '\n' : ' ')).join('')
      if (/[\p{Script=Han}]{2}/u.test(searchable.replace(/ +/g, ''))) {
        pages.push(searchable)
      } else {
        const original = page.getViewport({ scale: 1 })
        const viewport = page.getViewport({ scale: 2000 / Math.max(original.width, original.height) })
        const canvas = document.createElement('canvas')
        canvas.width = Math.ceil(viewport.width)
        canvas.height = Math.ceil(viewport.height)
        try {
          await page.render({ canvasContext: canvas.getContext('2d'), viewport }).promise
          pages.push(await readImage(canvas))
        } finally {
          canvas.width = canvas.height = 0
        }
      }
      page.cleanup()
    }
    return extractContractFields(pages.join('\n'))
  } finally {
    await Promise.all([worker?.terminate(), pdf?.destroy()])
  }
}
