import { defineIcon } from '../define'

export default defineIcon(
  '<g stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="2">' +
    '<path fill="currentColor" fill-opacity="0" stroke-dasharray="60" d="M12 3c4.97 0 9 4.03 9 9c0 4.97 -4.03 9 -9 9c-4.97 0 -9 -4.03 -9 -9c0 -4.97 4.03 -9 9 -9Z">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" dur="0.6s" values="60;0"/>' +
      '<animate fill="freeze" attributeName="fill-opacity" begin="1s" dur="0.15s" to=".3"/>' +
    '</path>' +
    '<path fill="none" stroke-dasharray="12" stroke-dashoffset="12" d="M12 7.5v4.5l3 2">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" begin="0.7s" dur="0.25s" to="0"/>' +
    '</path>' +
  '</g>',
)
