import { defineIcon } from '../define'

export default defineIcon(
  '<g stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="2">' +
    '<path fill="none" stroke-dasharray="44" d="M2 12c2.5 -4 6 -6 10 -6c4 0 7.5 2 10 6c-2.5 4 -6 6 -10 6c-4 0 -7.5 -2 -10 -6Z">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" dur="0.5s" values="44;0"/>' +
    '</path>' +
    '<circle cx="12" cy="12" r="0" fill="currentColor">' +
      '<animate fill="freeze" attributeName="r" begin="0.55s" dur="0.2s" to="3"/>' +
    '</circle>' +
    '<path fill="none" stroke-dasharray="26" stroke-dashoffset="26" d="M3.5 3.5l17 17">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" begin="0.4s" dur="0.3s" to="0"/>' +
    '</path>' +
  '</g>',
)
