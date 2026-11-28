import { defineIcon } from '../define'

export default defineIcon(
  '<g stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="2">' +
    '<path fill="none" stroke-dasharray="44" d="M3.5 10h17l-1.8-5.6c-0.15-0.5-0.6-0.9-1.1-0.9H6.4c-0.5 0-0.95 0.4-1.1 0.9L3.5 10Z">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" dur="0.4s" values="44;0"/>' +
    '</path>' +
    '<path fill="currentColor" fill-opacity="0" stroke-dasharray="52" d="M4.5 10h15v9.5c0 0.83-0.67 1.5-1.5 1.5H6c-0.83 0-1.5-0.67-1.5-1.5V10Z">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" begin="0.2s" dur="0.5s" values="52;0"/>' +
      '<animate fill="freeze" attributeName="fill-opacity" begin="0.8s" dur="0.15s" to=".3"/>' +
    '</path>' +
    '<path fill="none" stroke-dasharray="18" stroke-dashoffset="18" d="M9.5 21v-5.5c0-0.55 0.45-1 1-1h3c0.55 0 1 0.45 1 1V21">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" begin="0.75s" dur="0.25s" to="0"/>' +
    '</path>' +
  '</g>',
)
