import { defineIcon } from '../define'

export default defineIcon(
  '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="2">' +
    '<path stroke-dasharray="26" d="M6 18L18 6">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" dur="0.3s" values="26;0"/>' +
    '</path>' +
    '<path stroke-dasharray="16" stroke-dashoffset="16" d="M8.5 6H18v9.5">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" begin="0.25s" dur="0.25s" to="0"/>' +
    '</path>' +
  '</g>',
)
