/**
 * 鍖犲績鍧婂墠绔?API 鏈嶅姟
 * 瀵规帴鍚庣 Spring Boot RESTful API
 */

const API_BASE_URL = 'http://localhost:8080';
const AUTH_TOKEN_KEY = 'auth_token';

const isAbsoluteUrl = (url) =>
    /^https?:\/\//i.test(url) || /^data:/i.test(url) || /^blob:/i.test(url);

export const resolveImageUrl = (rawUrl, fallback = '') => {
    if (typeof rawUrl !== 'string') return fallback;
    const url = rawUrl.trim();
    if (!url) return fallback;
    if (isAbsoluteUrl(url)) return url;
    if (url.startsWith('//')) return `https:${url}`;
    if (url.startsWith('/')) return `${API_BASE_URL}${url}`;
    return `${API_BASE_URL}/${url}`;
};

const toImageArray = (value) => {
    if (Array.isArray(value)) {
        return value.map((item) => resolveImageUrl(item)).filter(Boolean);
    }
    if (typeof value === 'string' && value.trim()) {
        return [resolveImageUrl(value)];
    }
    return [];
};

const normalizeProduct = (product) => {
    if (!product || typeof product !== 'object') return product;
    const imageList = toImageArray(product.images);
    const mainImageList = toImageArray(product.mainImages);
    const singleImage = resolveImageUrl(product.image || product.mainImage || '');
    const images = imageList.length > 0
        ? imageList
        : (mainImageList.length > 0 ? mainImageList : (singleImage ? [singleImage] : []));

    return {
        ...product,
        images,
        mainImages: mainImageList.length > 0 ? mainImageList : images,
        image: singleImage || images[0] || '',
        mainImage: singleImage || images[0] || '',
        artisanAvatar: resolveImageUrl(product.artisanAvatar || ''),
    };
};

const normalizeOrderItem = (item) => {
    if (!item || typeof item !== 'object') return item;
    const image = resolveImageUrl(
        item.image || item.imageUrl || item.productImage || item.mainImage || '',
    );
    return {
        ...item,
        image,
    };
};

const normalizeOrder = (order) => {
    if (!order || typeof order !== 'object') return order;
    return {
        ...order,
        items: Array.isArray(order.items) ? order.items.map(normalizeOrderItem) : [],
    };
};

// 鑾峰彇瀛樺偍鐨凾oken
const getToken = () => {
    const sessionToken = sessionStorage.getItem(AUTH_TOKEN_KEY);
    if (sessionToken) return sessionToken;

    // 兼容旧版本：首次读取时把 localStorage token 迁移到 sessionStorage
    const legacyToken = localStorage.getItem(AUTH_TOKEN_KEY);
    if (legacyToken) {
        sessionStorage.setItem(AUTH_TOKEN_KEY, legacyToken);
        localStorage.removeItem(AUTH_TOKEN_KEY);
        return legacyToken;
    }
    return null;
};

// 璁剧疆Token
export const setToken = (token) => {
    sessionStorage.setItem(AUTH_TOKEN_KEY, token);
};

// 娓呴櫎Token
export const clearToken = () => {
    sessionStorage.removeItem(AUTH_TOKEN_KEY);
    // 清理旧版本遗留
    localStorage.removeItem(AUTH_TOKEN_KEY);
};

// 閫氱敤璇锋眰鏂规硶
const request = async (endpoint, options = {}) => {
    const token = getToken();

    const headers = {
        'Content-Type': 'application/json',
        ...(token ? { 'Authorization': `Bearer ${token}` } : {}),
        ...options.headers,
    };

    const response = await fetch(`${API_BASE_URL}${endpoint}`, {
        ...options,
        headers,
    });

    if (!response.ok) {
        const errorData = await response.json().catch(() => ({}));
        throw new Error(errorData.message || `璇锋眰澶辫触: ${response.status}`);
    }

    const result = await response.json();
    if (result && typeof result.code === 'number' && result.code !== 200) {
        throw new Error(result.message || '请求失败');
    }
    return result;
};

// ========== 璁よ瘉妯″潡 ==========

/**
 * 鍓嶅彴鐢ㄦ埛鐧诲綍(娑堣垂鑰?鍖犱汉)
 */
export const login = async (username, password) => {
    const res = await request('/api/auth/login', {
        method: 'POST',
        body: JSON.stringify({ username, password }),
    });

    if (res.code === 200 && res.data) {
        setToken(res.data.token);
        return res.data;
    }
    throw new Error(res.message || '鐧诲綍澶辫触');
};

/**
 * 绠＄悊鍛樼櫥褰?鐙珛鎺ュ彛)
 */
export const adminLogin = async (username, password) => {
    const res = await request('/api/admin/auth/login', {
        method: 'POST',
        body: JSON.stringify({ username, password }),
    });

    if (res.code === 200 && res.data) {
        setToken(res.data.token);
        return res.data;
    }
    throw new Error(res.message || '鐧诲綍澶辫触');
};

/**
 * 娑堣垂鑰呮敞鍐?
 */
export const register = async (data) => {
    const res = await request('/api/auth/register', {
        method: 'POST',
        body: JSON.stringify(data),
    });

    if (res.code !== 200) {
        throw new Error(res.message || '娉ㄥ唽澶辫触');
    }
};

/**
 * 鍖犱汉鍏ラ┗鐢宠
 */
export const registerArtisan = async (data) => {
    const res = await request('/api/auth/register/artisan', {
        method: 'POST',
        body: JSON.stringify(data),
    });

    if (res.code !== 200) {
        throw new Error(res.message || '鐢宠鎻愪氦澶辫触');
    }
};

/**
 * 閫€鍑虹櫥褰?
 */
export const logout = () => {
    clearToken();
};

// ========== 鍟嗗搧妯″潡 ==========

/**
 * 鑾峰彇鍟嗗搧鍒楄〃
 */
export const getProducts = async (params) => {
    const queryParams = new URLSearchParams();
    if (params?.category) queryParams.append('category', params.category.toString());
    if (params?.search) queryParams.append('search', params.search);
    if (params?.minPrice) queryParams.append('minPrice', params.minPrice.toString());
    if (params?.maxPrice) queryParams.append('maxPrice', params.maxPrice.toString());
    queryParams.append('page', (params?.page ?? 0).toString());
    queryParams.append('size', (params?.size ?? 20).toString());

    const res = await request(`/api/products?${queryParams}`);
    const data = res.data || {};
    return {
        ...data,
        content: Array.isArray(data.content) ? data.content.map(normalizeProduct) : [],
    };
};

/**
 * 鑾峰彇鍟嗗搧璇︽儏
 */
export const getProductById = async (id) => {
    const res = await request(`/api/products/${id}`);
    return normalizeProduct(res.data);
};

/**
 * 鑾峰彇鍒嗙被鍒楄〃
 */
export const getCategories = async () => {
    const res = await request('/api/products/categories');
    return res.data;
};

// ========== 璐墿杞︽ā鍧?==========

/**
 * 鑾峰彇璐墿杞?
 */
export const getCart = async () => {
    const res = await request('/api/cart');
    return (res.data || []).map((item) => ({
        ...item,
        product: normalizeProduct(item.product),
    }));
};

/**
 * 娣诲姞鍟嗗搧鍒拌喘鐗╄溅
 */
export const addToCart = async (productId) => {
    const rawProductId = typeof productId === 'object' && productId !== null
        ? (productId.id ?? productId.productId)
        : productId;
    const parsedProductId = Number.parseInt(String(rawProductId), 10);

    if (!Number.isInteger(parsedProductId) || parsedProductId <= 0) {
        throw new Error('商品ID无效，无法加入购物车');
    }

    await request('/api/cart', {
        method: 'POST',
        body: JSON.stringify({ productId: parsedProductId }),
    });
};

/**
 * 鏇存柊璐墿杞﹀晢鍝佹暟閲?
 */
export const updateCartItem = async (itemId, delta) => {
    await request(`/api/cart/${itemId}`, {
        method: 'PUT',
        body: JSON.stringify({ delta }),
    });
};

/**
 * 鍒犻櫎璐墿杞﹀晢鍝?
 */
export const removeFromCart = async (itemId) => {
    await request(`/api/cart/${itemId}`, {
        method: 'DELETE',
    });
};

// ========== 璁㈠崟妯″潡 ==========

/**
 * 鑾峰彇璁㈠崟鍒楄〃
 */
export const getOrders = async (params = {}) => {
    const queryParams = new URLSearchParams();
    queryParams.append('page', (params.page ?? 0).toString());
    queryParams.append('size', (params.size ?? 10).toString());
    if (params.status && params.status !== 'all') queryParams.append('status', params.status);
    if (params.keyword) queryParams.append('keyword', params.keyword);
    if (params.startTime) queryParams.append('startTime', params.startTime);
    if (params.endTime) queryParams.append('endTime', params.endTime);
    const res = await request(`/api/orders?${queryParams}`);
    const data = res.data || {};
    return {
        ...data,
        content: Array.isArray(data.content) ? data.content.map(normalizeOrder) : [],
    };
};

/**
 * 鍒涘缓璁㈠崟(浠庤喘鐗╄溅)
 */
export const createOrder = async () => {
    const res = await request('/api/orders', {
        method: 'POST',
    });
    return res.data;
};

/**
 * 鏀粯 dev璁㈠崟
 */
export const payOrder = async (orderId, paymentMethod = 'wechat') => {
    await request(`/api/orders/${orderId}/pay?paymentMethod=${paymentMethod}`, {
        method: 'PUT',
    });
};

/**
 * 鍙戣揣(鍖犱汉)
 */
export const shipOrder = async (orderId) => {
    await request(`/api/orders/${orderId}/ship`, {
        method: 'PUT',
    });
};

/**
 * 纭鏀惰揣
 */
export const confirmOrder = async (orderId) => {
    await request(`/api/orders/${orderId}/confirm`, {
        method: 'PUT',
    });
};

/**
 * 提交订单评价
 */
export const submitOrderReview = async (orderId, data) => {
    const res = await request(`/api/orders/${orderId}/review`, {
        method: 'PUT',
        body: JSON.stringify(data),
    });
    return res.data;
};

// ========== 瀹氬埗妯″潡 ==========

/**
 * 鑾峰彇瀹氬埗闇€姹傚垪琛?
 */
export const getCustomRequests = async () => {
    const res = await request('/api/custom/requests');
    return res.data;
};

/**
 * 鎻愪氦瀹氬埗闇€姹?
 */
export const submitCustomRequest = async (data) => {
    const res = await request('/api/custom/requests', {
        method: 'POST',
        body: JSON.stringify(data),
    });
    return res.data.id;
};

/**
 * 娓稿鎻愪氦瀹氬埗闇€姹?
 */
export const submitVisitorRequest = async (data) => {
    const res = await request('/api/custom/requests/visitor', {
        method: 'POST',
        body: JSON.stringify(data),
    });
    return res.data.id;
};

/**
 * 鏇存柊瀹氬埗闇€姹傜姸鎬? */
export const updateCustomRequestStatus = async (id, status) => {
    const statusMap = {
        communicating: 'COMMUNICATING',
        producing: 'PRODUCING',
        shipped: 'SHIPPED',
        completed: 'COMPLETED',
    };
    const targetStatus = statusMap[status] || status;
    const res = await request(`/api/custom/requests/${id}/status`, {
        method: 'PUT',
        body: JSON.stringify({ status: targetStatus }),
    });
    if (res.code !== 200) {
        throw new Error(res.message || '更新状态失败');
    }
};

/**
 * 鑾峰彇瀹氬埗璁㈠崟鍒楄〃
 */
export const getCustomOrders = async () => {
    const res = await request('/api/custom/orders');
    if (res.code !== 200) {
        throw new Error(res.message || '鑾峰彇瀹氬埗璁㈠崟澶辫触');
    }
    return res.data || [];
};

/**
 * 消费者确认定制订单收货
 */
export const markCustomOrderDelivered = async (orderId, afterSaleDays = 7) => {
    const res = await request(`/api/custom/orders/${orderId}/delivered`, {
        method: 'PUT',
        body: JSON.stringify({ afterSaleDays }),
    });
    return res.data;
};

/**
 * 鏇存柊瀹氬埗璁㈠崟闃舵
 */
export const updateCustomOrderStage = async (orderId, stage, subStatus) => {
    const res = await request(`/api/custom/orders/${orderId}/stage`, {
        method: 'PUT',
        body: JSON.stringify({ stage, subStatus }),
    });
    if (res.code !== 200) {
        throw new Error(res.message || '鏇存柊瀹氬埗璁㈠崟闃舵澶辫触');
    }
    return res.data;
};

/**
 * 鍖犱汉/涔板绛剧讲鍒朵綔纭
 */
export const signCustomOrder = async (orderId) => {
    const res = await request(`/api/custom/orders/${orderId}/sign`, {
        method: 'PUT',
    });
    if (res.code !== 200) {
        throw new Error(res.message || '绛剧讲澶辫触');
    }
    return res.data;
};

/**
 * 鏇存柊瀹氬埗璁㈠崟鐗╂祦
 */
export const updateCustomOrderLogistics = async (orderId, logistics) => {
    const res = await request(`/api/custom/orders/${orderId}/logistics`, {
        method: 'PUT',
        body: JSON.stringify(logistics),
    });
    if (res.code !== 200) {
        throw new Error(res.message || '鏇存柊鐗╂祦澶辫触');
    }
    return res.data;
};

// ========== 社区模块 ==========

export const getCommunityPosts = async (params = {}) => {
    const queryParams = new URLSearchParams();
    if (params.artisanId) queryParams.append('artisanId', params.artisanId);
    const suffix = queryParams.toString() ? `?${queryParams}` : '';
    const res = await request(`/api/posts${suffix}`);
    return (res.data || []).map((post) => ({
        ...post,
        artisanAvatar: resolveImageUrl(post?.artisanAvatar || ''),
        images: toImageArray(post?.images),
    }));
};

export const publishCommunityPost = async (data) => {
    const res = await request('/api/posts', {
        method: 'POST',
        body: JSON.stringify(data),
    });
    if (res.code !== 200 || !res.data) {
        throw new Error(res.message || '发布帖子失败');
    }
    return res.data;
};

export const updateCommunityPost = async (postId, data) => {
    const res = await request(`/api/posts/${postId}`, {
        method: 'PUT',
        body: JSON.stringify(data),
    });
    if (res.code !== 200 || !res.data) {
        throw new Error(res.message || '更新帖子失败');
    }
    return res.data;
};

export const deleteCommunityPost = async (postId) => {
    const res = await request(`/api/posts/${postId}`, {
        method: 'DELETE',
    });
    if (res.code !== 200) {
        throw new Error(res.message || '删除帖子失败');
    }
};

// ========== 鐢ㄦ埛妯″潡 ==========

/**
 * 鑾峰彇鐑棬鍖犱汉
 */
export const getPopularArtisans = async () => {
    const res = await request('/api/users/artisans/popular');
    return (res.data || []).map((artisan) => ({
        ...artisan,
        avatar: resolveImageUrl(artisan?.avatar || ''),
    }));
};

// ========== 绠＄悊鍚庡彴妯″潡 ==========

/**
 * 鑾峰彇绠＄悊鍚庡彴缁熻鏁版嵁
 */
export const getAdminStats = async () => {
    const res = await request('/api/admin/stats');
    return res.data;
};

/**
 * 鑾峰彇鐢ㄦ埛鍒楄〃(绠＄悊鍛?
 */
export const getUsers = async () => {
    const res = await request('/api/admin/users');
    return res.data;
};

/**
 * 鏇存柊鐢ㄦ埛鐘舵€?
 */
export const updateUserStatus = async (userId, status) => {
    await request(`/api/admin/users/${userId}/status`, {
        method: 'PUT',
        body: JSON.stringify({ status }),
    });
};

/**
 * 鑾峰彇寰呭鏍稿尃浜?
 */
export const getPendingArtisans = async () => {
    const res = await request('/api/admin/pending-artisans');
    return res.data;
};

/**
 * 瀹℃牳鍖犱汉
 */
export const verifyArtisan = async (artisanId, approved) => {
    await request(`/api/admin/artisans/${artisanId}/verify`, {
        method: 'PUT',
        body: JSON.stringify({ approved }),
    });
};

/**
 * 閫€娆捐鍗?
 */
export const refundOrder = async (orderId) => {
    await request(`/api/orders/${orderId}/refund`, {
        method: 'PUT',
    });
};

/**
 * 鑾峰彇鎵€鏈夊晢鍝?绠＄悊鍛橈紝鍚笅鏋?
 */
export const getAllProductsAdmin = async (page = 0, size = 20) => {
    const res = await request(`/api/admin/products?page=${page}&size=${size}`);
    const data = res.data || {};
    return {
        ...data,
        content: Array.isArray(data.content) ? data.content.map(normalizeProduct) : [],
    };
};

/**
 * 鏇存柊鍟嗗搧鐘舵€?绠＄悊鍛?
 */
export const updateProductStatus = async (productId, status) => {
    await request(`/api/admin/products/${productId}/status`, {
        method: 'PUT',
        body: JSON.stringify({ status }),
    });
};

/**
 * 鍖犱汉涓婃灦鏂板晢鍝?
 */
export const createProduct = async (data) => {
    const res = await request('/api/products', {
        method: 'POST',
        body: JSON.stringify(data),
    });
    if (res.code !== 200 || !res.data) {
        throw new Error(res.message || '涓婃灦鍟嗗搧澶辫触');
    }
    return res.data;
};

/**
 * 鑾峰彇褰撳墠鍖犱汉鑷繁鐨勫晢鍝佸垪琛?
 */
export const getMyProducts = async () => {
    const res = await request('/api/products/my');
    if (res.code !== 200) {
        throw new Error(res.message || '鑾峰彇鍟嗗搧鍒楄〃澶辫触');
    }
    return (res.data || []).map(normalizeProduct);
};

// ============ 鑱婂ぉ娑堟伅 API ============

/**
 * 鑾峰彇鑱婂ぉ鐨勪細璇濆垪琛?
 */
export const getChatConversations = async (requirementId) => {
    const res = await request(`/api/chat/${requirementId}/conversations`);
    if (res.code !== 200) {
        throw new Error(res.message || '鑾峰彇浼氳瘽鍒楄〃澶辫触');
    }
    return res.data || [];
};

/**
 * 鑾峰彇鑱婂ぉ璁板綍
 */
export const getChatMessages = async (requirementId, artisanId) => {
    let url = `/api/chat/${requirementId}/messages`;
    if (artisanId) url += `?artisanId=${artisanId}`;
    const res = await request(url);
    if (res.code !== 200) {
        throw new Error(res.message || '鑾峰彇鑱婂ぉ璁板綍澶辫触');
    }
    return res.data || [];
};

/**
 * 鍙戦€佽亰澶╂秷鎭?
 */
export const sendChatMessage = async (requirementId, data) => {
    const res = await request(`/api/chat/${requirementId}/messages`, {
        method: 'POST',
        body: JSON.stringify(data),
    });
    if (res.code !== 200 || !res.data) {
        throw new Error(res.message || '发送消息失败');
    }
    return res.data;
};

/**
 * 鏍囪鑱婂ぉ璁板綍涓哄凡璇?
 */
export const markChatAsRead = async (requirementId, artisanId) => {
    let url = `/api/chat/${requirementId}/read`;
    if (artisanId) url += `?artisanId=${artisanId}`;
    const res = await request(url, {
        method: 'PUT',
    });
    if (res.code !== 200) {
        throw new Error(res.message || '鏍囪宸茶澶辫触');
    }
    return res;
};

// ============ 璁捐鏂规 API ============

/**
 * 鍖犱汉鎻愪氦璁捐鏂规
 */
export const submitProposal = async (requirementId, data) => {
    const res = await request(`/api/custom/requests/${requirementId}/proposals`, {
        method: 'POST',
        body: JSON.stringify(data),
    });
    if (res.code !== 200 || !res.data) {
        throw new Error(res.message || '鎻愪氦鏂规澶辫触');
    }
    return res.data;
};

/**
 * 鑾峰彇鏂规鍒楄〃
 */
export const getProposals = async (requirementId, artisanId) => {
    let url = `/api/custom/requests/${requirementId}/proposals`;
    if (artisanId) url += `?artisanId=${artisanId}`;
    const res = await request(url);
    if (res.code !== 200) {
        throw new Error(res.message || '鑾峰彇鏂规澶辫触');
    }
    return res.data || [];
};

/**
 * 娑堣垂鑰呮帴鍙楁柟妗?
 */
export const acceptProposal = async (proposalId) => {
    const res = await request(`/api/custom/proposals/${proposalId}/accept`, {
        method: 'PUT',
    });
    if (res.code !== 200) {
        throw new Error(res.message || '鎿嶄綔澶辫触');
    }
};

/**
 * 娑堣垂鑰呮嫆缁濇柟妗?
 */
export const rejectProposal = async (proposalId) => {
    const res = await request(`/api/custom/proposals/${proposalId}/reject`, {
        method: 'PUT',
    });
    if (res.code !== 200) {
        throw new Error(res.message || '鎿嶄綔澶辫触');
    }
};

// ========== AI 鎺ㄨ崘妯″潡 ==========

/**
 * AI 鏅鸿兘鎺ㄨ崘鍖犱汉
 */
export const getAiRecommendation = async (requirement) => {
    const res = await request('/api/ai/recommend', {
        method: 'POST',
        body: JSON.stringify({ requirement }),
    });
    if (res.code === 200 && res.data) {
        return res.data;
    }
    throw new Error(res.message || 'AI 鎺ㄨ崘澶辫触');
};

/**
 * 鏈湴瀵诲尃鍖归厤
 */
export const matchArtisan = async (requirement) => {
    const res = await request('/api/artisan/match', {
        method: 'POST',
        body: JSON.stringify({ requirement }),
    });
    if (res.code === 200 && res.data) {
        return res.data;
    }
    throw new Error(res.message || '鑾峰彇鍖归厤鍖犱汉澶辫触');
};

/**
 * 宸茬櫥褰曟秷璐硅€呯敵璇锋垚涓烘墜宸ヨ壓浜?
 */
export const applyArtisan = async (data) => {
    const res = await request('/api/user/apply-artisan', {
        method: 'POST',
        body: JSON.stringify(data),
    });
    if (res.code !== 200) {
        throw new Error(res.message || '鎻愪氦鐢宠澶辫触');
    }
    return res.data;
};

// 瀵煎嚭榛樿瀵硅薄(鍏煎鍘熸湁瀵煎叆鏂瑰紡)
export default {
    login,
    adminLogin,
    register,
    registerArtisan,
    logout,
    getProducts,
    getProductById,
    getCategories,
    getCart,
    addToCart,
    updateCartItem,
    removeFromCart,
    getOrders,
    createOrder,
    payOrder,
    shipOrder,
    confirmOrder,
    submitOrderReview,
    getCustomRequests,
    submitCustomRequest,
    submitVisitorRequest,
    updateCustomRequestStatus,
    getCustomOrders,
    markCustomOrderDelivered,
    updateCustomOrderStage,
    signCustomOrder,
    updateCustomOrderLogistics,
    getCommunityPosts,
    publishCommunityPost,
    updateCommunityPost,
    deleteCommunityPost,
    getPopularArtisans,
    getAdminStats,
    getUsers,
    updateUserStatus,
    getPendingArtisans,
    verifyArtisan,
    refundOrder,
    getAllProductsAdmin,
    updateProductStatus,
    createProduct,
    getMyProducts,
    getChatConversations,
    getChatMessages,
    sendChatMessage,
    submitProposal,
    getProposals,
    acceptProposal,
    rejectProposal,
    getAiRecommendation,
    markChatAsRead,
};
