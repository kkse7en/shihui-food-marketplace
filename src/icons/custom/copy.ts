import { defineIcon } from '../define'

export default defineIcon(
  '<g stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="2">' +
    '<path fill="none" stroke-dasharray="34" d="M8 8V5c0 -0.55 0.45 -1 1 -1h10c0.55 0 1 0.45 1 1v10c0 0.55 -0.45 1 -1 1h-3">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" dur="0.4s" values="34;0"/>' +
    '</path>' +
    '<path fill="currentColor" fill-opacity="0" stroke-dasharray="44" d="M4 9c0 -0.55 0.45 -1 1 -1h10c0.55 0 1 0.45 1 1v10c0 0.55 -0.45 1 -1 1H5c-0.55 0 -1 -0.45 -1 -1V9Z">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" begin="0.25s" dur="0.45s" values="44;0"/>' +
      '<animate fill="freeze" attributeName="fill-opacity" begin="0.85s" dur="0.15s" to=".3"/>' +
    '</path>' +
  '</g>',
)
