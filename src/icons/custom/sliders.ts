import { defineIcon } from '../define'

export default defineIcon(
  '<g stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="2">' +
    '<g fill="none">' +
      '<path stroke-dasharray="18" d="M4 7h16">' +
        '<animate fill="freeze" attributeName="stroke-dashoffset" dur="0.3s" values="18;0"/>' +
      '</path>' +
      '<path stroke-dasharray="18" d="M4 12h16">' +
        '<animate fill="freeze" attributeName="stroke-dashoffset" begin="0.15s" dur="0.3s" values="18;0"/>' +
      '</path>' +
      '<path stroke-dasharray="18" d="M4 17h16">' +
        '<animate fill="freeze" attributeName="stroke-dashoffset" begin="0.3s" dur="0.3s" values="18;0"/>' +
      '</path>' +
    '</g>' +
    '<g fill="currentColor">' +
      '<circle cx="9" cy="7" r="0">' +
        '<animate fill="freeze" attributeName="r" begin="0.5s" dur="0.2s" to="2.2"/>' +
      '</circle>' +
      '<circle cx="15" cy="12" r="0">' +
        '<animate fill="freeze" attributeName="r" begin="0.62s" dur="0.2s" to="2.2"/>' +
      '</circle>' +
      '<circle cx="8" cy="17" r="0">' +
        '<animate fill="freeze" attributeName="r" begin="0.74s" dur="0.2s" to="2.2"/>' +
      '</circle>' +
    '</g>' +
  '</g>',
)
