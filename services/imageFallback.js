const toDataUri = (svg) => `data:image/svg+xml;charset=UTF-8,${encodeURIComponent(svg)}`;

const PRODUCT_FALLBACK = toDataUri(
    `<svg xmlns="http://www.w3.org/2000/svg" width="640" height="480" viewBox="0 0 640 480">
        <rect width="640" height="480" fill="#f3f4f6"/>
        <rect x="225" y="145" width="190" height="190" rx="16" fill="#e5e7eb"/>
        <circle cx="285" cy="205" r="20" fill="#d1d5db"/>
        <path d="M245 305l55-55 40 40 35-35 20 20v30H245z" fill="#cbd5e1"/>
        <text x="320" y="390" text-anchor="middle" font-family="Arial, sans-serif" font-size="24" fill="#9ca3af">Image</text>
    </svg>`,
);

const AVATAR_FALLBACK = toDataUri(
    `<svg xmlns="http://www.w3.org/2000/svg" width="200" height="200" viewBox="0 0 200 200">
        <rect width="200" height="200" fill="#f3f4f6"/>
        <circle cx="100" cy="78" r="36" fill="#d1d5db"/>
        <path d="M35 180c7-32 32-50 65-50s58 18 65 50" fill="#d1d5db"/>
    </svg>`,
);

const applyFallback = (event, fallback) => {
    const target = event?.target;
    if (!target) return;
    if (target.dataset.fallbackApplied === '1') return;
    target.dataset.fallbackApplied = '1';
    target.src = fallback;
};

export const onImageError = (event, fallback = PRODUCT_FALLBACK) => {
    applyFallback(event, fallback || PRODUCT_FALLBACK);
};

export const onAvatarError = (event, fallback = AVATAR_FALLBACK) => {
    applyFallback(event, fallback || AVATAR_FALLBACK);
};

export const imageFallbacks = {
    product: PRODUCT_FALLBACK,
    avatar: AVATAR_FALLBACK,
};
