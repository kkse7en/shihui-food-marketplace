import { defineIcon } from '../define'

export default defineIcon(
  '<g stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="2">' +
    '<path fill="currentColor" fill-opacity="0" stroke-dasharray="56" d="M12 3l8 4.2v9.6L12 21l-8-4.2V7.2L12 3Z">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" dur="0.55s" values="56;0"/>' +
      '<animate fill="freeze" attributeName="fill-opacity" begin="0.75s" dur="0.15s" to=".3"/>' +
    '</path>' +
    '<path fill="none" stroke-dasharray="18" stroke-dashoffset="18" d="M4 7.2l8 4.3l8-4.3M12 11.5V21">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" begin="0.45s" dur="0.3s" to="0"/>' +
    '</path>' +
    '<path fill="none" stroke-dasharray="10" stroke-dashoffset="10" d="M9.2 13.6l1.9 1.9l3.7-3.7">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" begin="0.85s" dur="0.25s" to="0"/>' +
    '</path>' +
  '</g>',
)
