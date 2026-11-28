import { defineIcon } from '../define'

export default defineIcon(
  '<g stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="2">' +
    '<path fill="currentColor" fill-opacity="0" stroke-dasharray="44" d="M2 12c2.5 -4 6 -6 10 -6c4 0 7.5 2 10 6c-2.5 4 -6 6 -10 6c-4 0 -7.5 -2 -10 -6Z">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" dur="0.5s" values="44;0"/>' +
      '<animate fill="freeze" attributeName="fill-opacity" begin="0.7s" dur="0.15s" to=".15"/>' +
    '</path>' +
    '<circle cx="12" cy="12" r="0" fill="currentColor">' +
      '<animate fill="freeze" attributeName="r" begin="0.6s" dur="0.25s" to="3"/>' +
    '</circle>' +
  '</g>',
)
