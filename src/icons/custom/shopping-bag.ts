import { defineIcon } from '../define'

export default defineIcon(
  '<g stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="2">' +
    '<path fill="currentColor" fill-opacity="0" stroke-dasharray="48" d="M5.5 8h13l-0.7 11.2c-0.06 1.03-0.92 1.8-1.95 1.8H8.15c-1.03 0-1.89-0.77-1.95-1.8L5.5 8Z">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" dur="0.5s" values="48;0"/>' +
      '<animate fill="freeze" attributeName="fill-opacity" begin="0.7s" dur="0.15s" to=".3"/>' +
    '</path>' +
    '<path fill="none" stroke-dasharray="14" stroke-dashoffset="14" d="M9 8V6.5c0-1.66 1.34-3 3-3s3 1.34 3 3V8">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" begin="0.5s" dur="0.25s" to="0"/>' +
    '</path>' +
  '</g>',
)
