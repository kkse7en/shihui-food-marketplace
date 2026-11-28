import { defineIcon } from '../define'

export default defineIcon(
  '<g stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="2">' +
    '<path fill="none" stroke-dasharray="22" d="M8.5 11V8a3.5 3.5 0 0 1 7 0v3">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" dur="0.35s" values="22;0"/>' +
    '</path>' +
    '<path fill="currentColor" fill-opacity="0" stroke-dasharray="48" d="M5 11h14c0.55 0 1 0.45 1 1v7c0 0.55 -0.45 1 -1 1H5c-0.55 0 -1 -0.45 -1 -1v-7c0 -0.55 0.45 -1 1 -1Z">' +
      '<animate fill="freeze" attributeName="stroke-dashoffset" begin="0.25s" dur="0.5s" values="48;0"/>' +
      '<animate fill="freeze" attributeName="fill-opacity" begin="0.85s" dur="0.15s" to=".3"/>' +
    '</path>' +
    '<g fill="none">' +
      '<circle cx="12" cy="14.8" r="0" fill="none">' +
        '<animate fill="freeze" attributeName="r" begin="0.8s" dur="0.2s" to="1.2"/>' +
      '</circle>' +
      '<path stroke-dasharray="4" stroke-dashoffset="4" d="M12 16v2">' +
        '<animate fill="freeze" attributeName="stroke-dashoffset" begin="0.95s" dur="0.15s" to="0"/>' +
      '</path>' +
    '</g>' +
  '</g>',
)
