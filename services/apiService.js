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
const getToken = () => {
    const sessionToken = sessionStorage.getItem(AUTH_TOKEN_KEY);
    if (sessionToken) return sessionToken;
    const legacyToken = localStorage.getItem(AUTH_TOKEN_KEY);
    if (legacyToken) {
        sessionStorage.setItem(AUTH_TOKEN_KEY, legacyToken);
        localStorage.removeItem(AUTH_TOKEN_KEY);
        return legacyToken;
    }
    return null;
};
export const setToken = (token) => {
    sessionStorage.setItem(AUTH_TOKEN_KEY, token);
};
export const clearToken = () => {
    sessionStorage.removeItem(AUTH_TOKEN_KEY);
    localStorage.removeItem(AUTH_TOKEN_KEY);
};
const request = async (endpoint, options = {}) => {
    const token = getToken();
    const isFormData = typeof FormData !== 'undefined' && options.body instanceof FormData;

    const headers = {
        ...(token ? { 'Authorization': `Bearer ${token}` } : {}),
        ...options.headers,
    };
    if (!isFormData && !headers['Content-Type']) {
        headers['Content-Type'] = 'application/json';
    }

    const response = await fetch(`${API_BASE_URL}${endpoint}`, {
        ...options,
        headers,
    });

    if (!response.ok) {
        const errorData = await response.json().catch(() => ({}));
        throw new Error(errorData.message || `请求失败: ${response.status}`);
    }

    const result = await response.json();
    if (result && typeof result.code === 'number' && result.code !== 200) {
        throw new Error(result.message || '请求失败');
    }
    return result;
};

export const login = async (username, password) => {
    const res = await request('/api/auth/login', {
        method: 'POST',
        body: JSON.stringify({ username, password }),
    });

    if (res.code === 200 && res.data) {
        setToken(res.data.token);
        return res.data;
    }
    throw new Error(res.message || '登录失败');
};

export const adminLogin = async (username, password) => {
    const res = await request('/api/admin/auth/login', {
        method: 'POST',
        body: JSON.stringify({ username, password }),
    });

    if (res.code === 200 && res.data) {
        setToken(res.data.token);
        return res.data;
    }
    throw new Error(res.message || '登录失败');
};

export const register = async (data) => {
    const res = await request('/api/auth/register', {
        method: 'POST',
        body: JSON.stringify(data),
    });

    if (res.code !== 200) {
        throw new Error(res.message || '注册失败');
    }
};

export const registerArtisan = async (data) => {
    const res = await request('/api/auth/register/artisan', {
        method: 'POST',
        body: JSON.stringify(data),
    });

    if (res.code !== 200) {
        throw new Error(res.message || '申请提交失败');
    }
};

export const logout = () => {
    clearToken();
};

export const getProducts = async (params) => {
    const queryParams = new URLSearchParams();
    if (params?.artisanId) queryParams.append('artisanId', params.artisanId.toString());
    if (params?.category) queryParams.append('category', params.category.toString());
    if (params?.search) queryParams.append('search', params.search);
    if (params?.minPrice) queryParams.append('minPrice', params.minPrice.toString());
    if (params?.maxPrice) queryParams.append('maxPrice', params.maxPrice.toString());
    if (params?.material) queryParams.append('material', params.material);
    if (params?.style) queryParams.append('style', params.style);
    if (params?.tag) queryParams.append('tag', params.tag);
    queryParams.append('page', (params?.page ?? 0).toString());
    queryParams.append('size', (params?.size ?? 20).toString());

    const res = await request(`/api/products?${queryParams}`);
    const data = res.data || {};
    return {
        ...data,
        content: Array.isArray(data.content) ? data.content.map(normalizeProduct) : [],
    };
};

export const getProductById = async (id) => {
    const res = await request(`/api/products/${id}`);
    return normalizeProduct(res.data);
};

export const getCategories = async () => {
    const res = await request('/api/products/categories');
    return res.data;
};

export const getProductFilters = async () => {
    const res = await request('/api/products/filters');
    return res.data || { materials: [], styles: [], tags: [] };
};

export const getCart = async () => {
    const res = await request('/api/cart');
    return (res.data || []).map((item) => ({
        ...item,
        product: normalizeProduct(item.product),
    }));
};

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

export const updateCartItem = async (itemId, delta) => {
    await request(`/api/cart/${itemId}`, {
        method: 'PUT',
        body: JSON.stringify({ delta }),
    });
};

export const removeFromCart = async (itemId) => {
    await request(`/api/cart/${itemId}`, {
        method: 'DELETE',
    });
};

export const getAddresses = async () => {
    const res = await request('/api/addresses');
    return res.data || [];
};

export const createAddress = async (payload) => {
    const res = await request('/api/addresses', {
        method: 'POST',
        body: JSON.stringify(payload),
    });
    return res.data;
};

export const updateAddress = async (addressId, payload) => {
    const res = await request(`/api/addresses/${addressId}`, {
        method: 'PUT',
        body: JSON.stringify(payload),
    });
    return res.data;
};

export const setDefaultAddress = async (addressId) => {
    const res = await request(`/api/addresses/${addressId}/default`, {
        method: 'PUT',
    });
    return res.data;
};

export const deleteAddress = async (addressId) => {
    await request(`/api/addresses/${addressId}`, {
        method: 'DELETE',
    });
};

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

export const createOrder = async (payload = {}) => {
    const requestBody = typeof payload === 'object' && payload !== null
        ? payload
        : (payload ? { addressId: payload } : {});
    const res = await request('/api/orders', {
        method: 'POST',
        body: JSON.stringify(requestBody),
    });
    return Array.isArray(res.data) ? res.data.map(normalizeOrder) : res.data;
};

export const prepareOrderPayment = async (orderId, paymentMethod = 'wechat') => {
    const res = await request(`/api/orders/${orderId}/payment-session?paymentMethod=${paymentMethod}`);
    return res.data;
};

export const payOrder = async (orderId, paymentMethod = 'wechat') => {
    await request(`/api/orders/${orderId}/pay?paymentMethod=${paymentMethod}`, {
        method: 'PUT',
    });
};

export const shipOrder = async (orderId, logistics = {}) => {
    await request(`/api/orders/${orderId}/ship`, {
        method: 'PUT',
        body: JSON.stringify(logistics),
    });
};

export const confirmOrder = async (orderId) => {
    await request(`/api/orders/${orderId}/confirm`, {
        method: 'PUT',
    });
};

export const requestOrderRefund = async (orderId) => {
    await request(`/api/orders/${orderId}/refund-request`, {
        method: 'PUT',
    });
};

export const submitOrderReview = async (orderId, data) => {
    const res = await request(`/api/orders/${orderId}/review`, {
        method: 'PUT',
        body: JSON.stringify(data),
    });
    return res.data;
};

export const getCustomRequests = async () => {
    const res = await request('/api/custom/requests');
    return res.data;
};

export const submitCustomRequest = async (data) => {
    const res = await request('/api/custom/requests', {
        method: 'POST',
        body: JSON.stringify(data),
    });
    return res.data;
};

export const submitVisitorRequest = async (data) => {
    const res = await request('/api/custom/requests/visitor', {
        method: 'POST',
        body: JSON.stringify(data),
    });
    return res.data;
};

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

export const rejectCustomRequestInvitation = async (id) => {
    const res = await request(`/api/custom/requests/${id}/reject-invitation`, {
        method: 'PUT',
    });
    if (res.code !== 200) {
        throw new Error(res.message || '拒绝定制需求失败');
    }
};

export const getCustomOrders = async () => {
    const res = await request('/api/custom/orders');
    if (res.code !== 200) {
        throw new Error(res.message || '获取定制订单失败');
    }
    return res.data || [];
};

export const markCustomOrderDelivered = async (orderId, afterSaleDays = 7) => {
    const res = await request(`/api/custom/orders/${orderId}/delivered`, {
        method: 'PUT',
        body: JSON.stringify({ afterSaleDays }),
    });
    return res.data;
};

export const requestCustomOrderRefund = async (orderId) => {
    const res = await request(`/api/custom/orders/${orderId}/refund-request`, {
        method: 'PUT',
    });
    if (res.code !== 200) {
        throw new Error(res.message || '拒绝收货失败');
    }
    return res.data;
};

export const refundCustomOrder = async (orderId) => {
    const res = await request(`/api/custom/orders/${orderId}/refund`, {
        method: 'PUT',
    });
    if (res.code !== 200) {
        throw new Error(res.message || '退款失败');
    }
    return res.data;
};

export const updateCustomOrderStage = async (orderId, stage, subStatus) => {
    const res = await request(`/api/custom/orders/${orderId}/stage`, {
        method: 'PUT',
        body: JSON.stringify({ stage, subStatus }),
    });
    if (res.code !== 200) {
        throw new Error(res.message || '更新定制订单阶段失败');
    }
    return res.data;
};

export const signCustomOrder = async (orderId) => {
    const res = await request(`/api/custom/orders/${orderId}/sign`, {
        method: 'PUT',
    });
    if (res.code !== 200) {
        throw new Error(res.message || '签收失败');
    }
    return res.data;
};

export const updateCustomOrderLogistics = async (orderId, logistics) => {
    const res = await request(`/api/custom/orders/${orderId}/logistics`, {
        method: 'PUT',
        body: JSON.stringify(logistics),
    });
    if (res.code !== 200) {
        throw new Error(res.message || '更新物流失败');
    }
    return res.data;
};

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

export const togglePostLike = async (postId) => {
    const res = await request(`/api/posts/${postId}/like`, {
        method: 'POST',
    });
    if (res.code !== 200) {
        throw new Error(res.message || '点赞失败');
    }
    return res.data; // true表示已点赞，false表示已取消
};

export const recordProductView = async (productId) => {
    await request(`/api/ai/views/${productId}`, {
        method: 'POST',
    });
};

export const getFavoriteProducts = async () => {
    const res = await request('/api/ai/favorites');
    return res.data || [];
};

export const addFavoriteProduct = async (productId) => {
    await request(`/api/ai/favorites/${productId}`, {
        method: 'POST',
    });
};

export const removeFavoriteProduct = async (productId) => {
    await request(`/api/ai/favorites/${productId}`, {
        method: 'DELETE',
    });
};

export const getPopularArtisans = async () => {
    const res = await request('/api/users/artisans/popular');
    return (res.data || []).map((artisan) => ({
        ...artisan,
        avatar: resolveImageUrl(artisan?.avatar || ''),
    }));
};

export const getFollowedArtisanIds = async () => {
    const res = await request('/api/users/artisans/follows');
    return res.data || [];
};

export const getArtisanFollowStatus = async (artisanId) => {
    const res = await request(`/api/users/artisans/${artisanId}/follow-status`);
    return res.data;
};

export const followArtisan = async (artisanId) => {
    const res = await request(`/api/users/artisans/${artisanId}/follow`, {
        method: 'POST',
    });
    if (res.code !== 200) {
        throw new Error(res.message || '关注匠人失败');
    }
    return res.data;
};

export const unfollowArtisan = async (artisanId) => {
    const res = await request(`/api/users/artisans/${artisanId}/follow`, {
        method: 'DELETE',
    });
    if (res.code !== 200) {
        throw new Error(res.message || '取消关注失败');
    }
    return res.data;
};

export const getAdminStats = async () => {
    const res = await request('/api/admin/stats');
    return res.data;
};

export const getUsers = async () => {
    const res = await request('/api/admin/users');
    return res.data;
};

export const updateUserStatus = async (userId, status) => {
    await request(`/api/admin/users/${userId}/status`, {
        method: 'PUT',
        body: JSON.stringify({ status }),
    });
};

export const getPendingArtisans = async () => {
    const res = await request('/api/admin/pending-artisans');
    return res.data;
};

export const verifyArtisan = async (artisanId, approved) => {
    await request(`/api/admin/artisans/${artisanId}/verify`, {
        method: 'PUT',
        body: JSON.stringify({ approved }),
    });
};

export const refundOrder = async (orderId) => {
    await request(`/api/orders/${orderId}/refund`, {
        method: 'PUT',
    });
};

export const getAllProductsAdmin = async (page = 0, size = 20) => {
    const res = await request(`/api/admin/products?page=${page}&size=${size}`);
    const data = res.data || {};
    return {
        ...data,
        content: Array.isArray(data.content) ? data.content.map(normalizeProduct) : [],
    };
};

export const updateProductStatus = async (productId, status) => {
    await request(`/api/admin/products/${productId}/status`, {
        method: 'PUT',
        body: JSON.stringify({ status }),
    });
};

export const getAdminCommunityPosts = async (status = 'all') => {
    const suffix = status && status !== 'all' ? `?status=${status}` : '';
    const res = await request(`/api/admin/posts${suffix}`);
    return (res.data || []).map((post) => ({
        ...post,
        artisanAvatar: resolveImageUrl(post?.artisanAvatar || ''),
        images: toImageArray(post?.images),
    }));
};

export const reviewCommunityPost = async (postId, payload) => {
    const res = await request(`/api/admin/posts/${postId}/review`, {
        method: 'PUT',
        body: JSON.stringify(payload),
    });
    if (res.code !== 200 || !res.data) {
        throw new Error(res.message || '审核帖子失败');
    }
    return res.data;
};

export const createProduct = async (data) => {
    const res = await request('/api/products', {
        method: 'POST',
        body: JSON.stringify(data),
    });
    if (res.code !== 200 || !res.data) {
        throw new Error(res.message || '上架商品失败');
    }
    return res.data;
};

export const uploadProductImages = async (files) => {
    const formData = new FormData();
    for (const file of files || []) {
        formData.append('files', file);
    }
    const res = await request('/api/files/products', {
        method: 'POST',
        body: formData,
    });
    if (res.code !== 200 || !Array.isArray(res.data)) {
        throw new Error(res.message || '上传商品图片失败');
    }
    return res.data.map((item) => resolveImageUrl(item?.url || ''));
};

export const uploadCommunityImages = async (files) => {
    const formData = new FormData();
    for (const file of files || []) {
        formData.append('files', file);
    }
    const res = await request('/api/files/community', {
        method: 'POST',
        body: formData,
    });
    if (res.code !== 200 || !Array.isArray(res.data)) {
        throw new Error(res.message || '上传社区图片失败');
    }
    return res.data.map((item) => resolveImageUrl(item?.url || ''));
};

export const getMyProducts = async () => {
    const res = await request('/api/products/my');
    if (res.code !== 200) {
        throw new Error(res.message || '获取商品列表失败');
    }
    return (res.data || []).map(normalizeProduct);
};

export const getChatConversations = async (requirementId) => {
    const res = await request(`/api/chat/${requirementId}/conversations`);
    if (res.code !== 200) {
        throw new Error(res.message || '获取会话列表失败');
    }
    return res.data || [];
};

export const getChatInbox = async () => {
    const res = await request('/api/chat/inbox');
    if (res.code !== 200) {
        throw new Error(res.message || '获取消息列表失败');
    }
    return res.data || [];
};

export const getChatMessages = async (requirementId, artisanId) => {
    let url = `/api/chat/${requirementId}/messages`;
    if (artisanId) url += `?artisanId=${artisanId}`;
    const res = await request(url);
    if (res.code !== 200) {
        throw new Error(res.message || '获取聊天记录失败');
    }
    return res.data || [];
};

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

export const markChatAsRead = async (requirementId, artisanId) => {
    let url = `/api/chat/${requirementId}/read`;
    if (artisanId) url += `?artisanId=${artisanId}`;
    const res = await request(url, {
        method: 'PUT',
    });
    if (res.code !== 200) {
        throw new Error(res.message || '标记已读失败');
    }
    return res;
};

export const submitProposal = async (requirementId, data) => {
    const res = await request(`/api/custom/requests/${requirementId}/proposals`, {
        method: 'POST',
        body: JSON.stringify(data),
    });
    if (res.code !== 200 || !res.data) {
        throw new Error(res.message || '提交方案失败');
    }
    return res.data;
};

export const getProposals = async (requirementId, artisanId) => {
    let url = `/api/custom/requests/${requirementId}/proposals`;
    if (artisanId) url += `?artisanId=${artisanId}`;
    const res = await request(url);
    if (res.code !== 200) {
        throw new Error(res.message || '获取方案失败');
    }
    return res.data || [];
};

export const acceptProposal = async (proposalId) => {
    const res = await request(`/api/custom/proposals/${proposalId}/accept`, {
        method: 'PUT',
    });
    if (res.code !== 200) {
        throw new Error(res.message || '操作失败');
    }
};

export const rejectProposal = async (proposalId) => {
    const res = await request(`/api/custom/proposals/${proposalId}/reject`, {
        method: 'PUT',
    });
    if (res.code !== 200) {
        throw new Error(res.message || '操作失败');
    }
};

export const getAiRecommendation = async (requirement) => {
    const res = await request('/api/ai/recommend', {
        method: 'POST',
        body: JSON.stringify({ requirement: requirement || '' }),
    });
    if (res.code === 200 && res.data) {
        return {
            ...res.data,
            productRecommendations: Array.isArray(res.data.productRecommendations)
                ? res.data.productRecommendations.map((item) => ({
                    ...item,
                    image: resolveImageUrl(item?.image || ''),
                    artisanAvatar: resolveImageUrl(item?.artisanAvatar || ''),
                }))
                : [],
        };
    }
    throw new Error(res.message || 'AI 推荐失败');
};

export const matchArtisan = async (requirement) => {
    const res = await request('/api/artisan/match', {
        method: 'POST',
        body: JSON.stringify({ requirement }),
    });
    if (res.code === 200 && res.data) {
        return res.data;
    }
    throw new Error(res.message || '获取匹配匠人失败');
};

export const applyArtisan = async (data) => {
    const res = await request('/api/user/apply-artisan', {
        method: 'POST',
        body: JSON.stringify(data),
    });
    if (res.code !== 200) {
        throw new Error(res.message || '提交申请失败');
    }
    return res.data;
};

// ============ 广告位API ============

/**
 * 根据位置编码获取广告内容(前端展示)
 * @param {string} positionCode - 位置编码(如 HOME_BANNER, HOME_RECOMMEND)
 */
export const getAdContentsByCode = async (positionCode) => {
    const res = await request(`/api/ads/position/${positionCode}`);
    return (res.data || []).map((item) => ({
        ...item,
        imageUrl: resolveImageUrl(item?.imageUrl || ''),
    }));
};

/**
 * 批量获取多个广告位的内容
 * @param {string[]} positionCodes - 位置编码数组
 */
export const getAdContentsBatch = async (positionCodes) => {
    const res = await request('/api/ads/batch', {
        method: 'POST',
        body: JSON.stringify(positionCodes),
    });
    const result = res.data || {};
    Object.keys(result).forEach((key) => {
        result[key] = (result[key] || []).map((item) => ({
            ...item,
            imageUrl: resolveImageUrl(item?.imageUrl || ''),
        }));
    });
    return result;
};

/**
 * 获取所有启用的广告位
 */
export const getEnabledAdPositions = async () => {
    const res = await request('/api/ads/positions');
    return res.data || [];
};

// ============ 广告位管理API(后台管理) ============

/**
 * 分页获取广告位列表
 */
export const getAdPositions = async (params = {}) => {
    const queryParams = new URLSearchParams();
    if (params.keyword) queryParams.append('keyword', params.keyword);
    queryParams.append('page', (params.page ?? 0).toString());
    queryParams.append('size', (params.size ?? 10).toString());
    const res = await request(`/api/admin/ads/positions?${queryParams}`);
    return res.data || {};
};

/**
 * 获取广告位详情
 */
export const getAdPositionById = async (id) => {
    const res = await request(`/api/admin/ads/positions/${id}`);
    return res.data;
};

/**
 * 创建广告位
 */
export const createAdPosition = async (data) => {
    const res = await request('/api/admin/ads/positions', {
        method: 'POST',
        body: JSON.stringify(data),
    });
    if (res.code !== 200 || !res.data) {
        throw new Error(res.message || '创建广告位失败');
    }
    return res.data;
};

/**
 * 更新广告位
 */
export const updateAdPosition = async (id, data) => {
    const res = await request(`/api/admin/ads/positions/${id}`, {
        method: 'PUT',
        body: JSON.stringify(data),
    });
    if (res.code !== 200 || !res.data) {
        throw new Error(res.message || '更新广告位失败');
    }
    return res.data;
};

/**
 * 删除广告位
 */
export const deleteAdPosition = async (id) => {
    const res = await request(`/api/admin/ads/positions/${id}`, {
        method: 'DELETE',
    });
    if (res.code !== 200) {
        throw new Error(res.message || '删除广告位失败');
    }
};

/**
 * 更新广告位状态
 */
export const updateAdPositionStatus = async (id, status) => {
    const res = await request(`/api/admin/ads/positions/${id}/status`, {
        method: 'PUT',
        body: JSON.stringify({ status }),
    });
    if (res.code !== 200) {
        throw new Error(res.message || '更新状态失败');
    }
};

/**
 * 分页获取广告内容列表
 */
export const getAdContents = async (params = {}) => {
    const queryParams = new URLSearchParams();
    if (params.positionId != null) queryParams.append('positionId', params.positionId);
    if (params.status != null) queryParams.append('status', params.status);
    if (params.keyword) queryParams.append('keyword', params.keyword);
    queryParams.append('page', (params.page ?? 0).toString());
    queryParams.append('size', (params.size ?? 10).toString());
    const res = await request(`/api/admin/ads/contents?${queryParams}`);
    const data = res.data || {};
    return {
        ...data,
        content: Array.isArray(data.content) ? data.content.map((item) => ({
            ...item,
            imageUrl: resolveImageUrl(item?.imageUrl || ''),
        })) : [],
    };
};

/**
 * 获取广告位下的所有广告内容
 */
export const getAdContentsByPositionId = async (positionId) => {
    const res = await request(`/api/admin/ads/contents/by-position/${positionId}`);
    return (res.data || []).map((item) => ({
        ...item,
        imageUrl: resolveImageUrl(item?.imageUrl || ''),
    }));
};

/**
 * 获取广告内容详情
 */
export const getAdContentById = async (id) => {
    const res = await request(`/api/admin/ads/contents/${id}`);
    if (res.data) {
        res.data.imageUrl = resolveImageUrl(res.data.imageUrl || '');
    }
    return res.data;
};

/**
 * 创建广告内容
 */
export const createAdContent = async (data) => {
    const res = await request('/api/admin/ads/contents', {
        method: 'POST',
        body: JSON.stringify(data),
    });
    if (res.code !== 200 || !res.data) {
        throw new Error(res.message || '创建广告内容失败');
    }
    return res.data;
};

/**
 * 更新广告内容
 */
export const updateAdContent = async (id, data) => {
    const res = await request(`/api/admin/ads/contents/${id}`, {
        method: 'PUT',
        body: JSON.stringify(data),
    });
    if (res.code !== 200 || !res.data) {
        throw new Error(res.message || '更新广告内容失败');
    }
    return res.data;
};

/**
 * 删除广告内容
 */
export const deleteAdContent = async (id) => {
    const res = await request(`/api/admin/ads/contents/${id}`, {
        method: 'DELETE',
    });
    if (res.code !== 200) {
        throw new Error(res.message || '删除广告内容失败');
    }
};

/**
 * 更新广告内容状态
 */
export const updateAdContentStatus = async (id, status) => {
    const res = await request(`/api/admin/ads/contents/${id}/status`, {
        method: 'PUT',
        body: JSON.stringify({ status }),
    });
    if (res.code !== 200) {
        throw new Error(res.message || '更新状态失败');
    }
};

/**
 * 上传广告图片
 */
export const uploadAdImage = async (file) => {
    const formData = new FormData();
    formData.append('files', file);
    const res = await request('/api/files/products', {
        method: 'POST',
        body: formData,
    });
    if (res.code !== 200 || !Array.isArray(res.data) || res.data.length === 0) {
        throw new Error(res.message || '上传图片失败');
    }
    return resolveImageUrl(res.data[0]?.url || '');
};

// ============ 分类管理API ============

export const getAdminCategories = async () => {
    const res = await request('/api/admin/categories');
    return res.data;
};

export const createCategory = async (data) => {
    const res = await request('/api/admin/categories', {
        method: 'POST',
        body: JSON.stringify(data),
    });
    return res.data;
};

export const updateCategory = async (id, data) => {
    const res = await request(`/api/admin/categories/${id}`, {
        method: 'PUT',
        body: JSON.stringify(data),
    });
    return res.data;
};

export const deleteCategory = async (id) => {
    const res = await request(`/api/admin/categories/${id}`, {
        method: 'DELETE',
    });
    return res.data;
};

export const updateCategorySort = async (id, sortOrder) => {
    const res = await request(`/api/admin/categories/${id}/sort`, {
        method: 'PUT',
        body: JSON.stringify({ sortOrder }),
    });
    return res.data;
};

// ============ 标签管理API ============

export const getAdminTags = async () => {
    const res = await request('/api/admin/tags');
    return res.data;
};

export const getAdminTagsPage = async (params) => {
    const query = new URLSearchParams(params).toString();
    const res = await request(`/api/admin/tags/page?${query}`);
    return res.data;
};

export const createTag = async (data) => {
    const res = await request('/api/admin/tags', {
        method: 'POST',
        body: JSON.stringify(data),
    });
    return res.data;
};

export const updateTag = async (id, data) => {
    const res = await request(`/api/admin/tags/${id}`, {
        method: 'PUT',
        body: JSON.stringify(data),
    });
    return res.data;
};

export const deleteTag = async (id) => {
    const res = await request(`/api/admin/tags/${id}`, {
        method: 'DELETE',
    });
    return res.data;
};

export const mergeTags = async (targetId, sourceIds) => {
    const res = await request('/api/admin/tags/merge', {
        method: 'POST',
        body: JSON.stringify({ targetId, sourceIds }),
    });
    return res.data;
};

export const updateTagStatus = async (id, status) => {
    const res = await request(`/api/admin/tags/${id}/status`, {
        method: 'PUT',
        body: JSON.stringify({ status }),
    });
    return res.data;
};

// ============ 财务管理API ============

export const getFinanceTransactions = async (params) => {
    const query = new URLSearchParams(params).toString();
    const res = await request(`/api/admin/finance/transactions?${query}`);
    return res.data;
};

export const getSettlements = async (params) => {
    const query = new URLSearchParams(params).toString();
    const res = await request(`/api/admin/finance/settlements?${query}`);
    return res.data;
};

export const getPendingArtisansForSettlement = async () => {
    const res = await request('/api/admin/finance/settlements/pending-artisans');
    return res.data;
};

export const createSettlement = async (data) => {
    const res = await request('/api/admin/finance/settlements', {
        method: 'POST',
        body: JSON.stringify(data),
    });
    return res.data;
};

export const confirmSettlement = async (id) => {
    const res = await request(`/api/admin/finance/settlements/${id}/confirm`, {
        method: 'PUT',
    });
    return res.data;
};

export const getFinanceOverview = async () => {
    const res = await request('/api/admin/finance/overview');
    return res.data;
};

export default {
    login,
    adminLogin,
    register,
    registerArtisan,
    logout,
    getProducts,
    getProductById,
    getCategories,
    getProductFilters,
    getCart,
    addToCart,
    updateCartItem,
    removeFromCart,
    getAddresses,
    createAddress,
    updateAddress,
    setDefaultAddress,
    deleteAddress,
    getOrders,
    createOrder,
    prepareOrderPayment,
    payOrder,
    shipOrder,
    confirmOrder,
    requestOrderRefund,
    submitOrderReview,
    getCustomRequests,
    submitCustomRequest,
    submitVisitorRequest,
    updateCustomRequestStatus,
    rejectCustomRequestInvitation,
    getCustomOrders,
    markCustomOrderDelivered,
    requestCustomOrderRefund,
    refundCustomOrder,
    updateCustomOrderStage,
    signCustomOrder,
    updateCustomOrderLogistics,
    getCommunityPosts,
    publishCommunityPost,
    updateCommunityPost,
    deleteCommunityPost,
    togglePostLike,
    recordProductView,
    getFavoriteProducts,
    addFavoriteProduct,
    removeFavoriteProduct,
    getPopularArtisans,
    getFollowedArtisanIds,
    getArtisanFollowStatus,
    followArtisan,
    unfollowArtisan,
    getAdminStats,
    getUsers,
    updateUserStatus,
    getPendingArtisans,
    verifyArtisan,
    refundOrder,
    getAllProductsAdmin,
    updateProductStatus,
    getAdminCommunityPosts,
    reviewCommunityPost,
    createProduct,
    uploadProductImages,
    uploadCommunityImages,
    getMyProducts,
    getChatConversations,
    getChatInbox,
    getChatMessages,
    sendChatMessage,
    submitProposal,
    getProposals,
    acceptProposal,
    rejectProposal,
    getAiRecommendation,
    markChatAsRead,
    // 广告位API
    getAdContentsByCode,
    getAdContentsBatch,
    getEnabledAdPositions,
    getAdPositions,
    getAdPositionById,
    createAdPosition,
    updateAdPosition,
    deleteAdPosition,
    updateAdPositionStatus,
    getAdContents,
    getAdContentsByPositionId,
    getAdContentById,
    createAdContent,
    updateAdContent,
    deleteAdContent,
    updateAdContentStatus,
    uploadAdImage,
    // 分类管理API
    getAdminCategories,
    createCategory,
    updateCategory,
    deleteCategory,
    updateCategorySort,
    // 标签管理API
    getAdminTags,
    getAdminTagsPage,
    createTag,
    updateTag,
    deleteTag,
    mergeTags,
    updateTagStatus,
    // 财务管理API
    getFinanceTransactions,
    getSettlements,
    getPendingArtisansForSettlement,
    createSettlement,
    confirmSettlement,
    getFinanceOverview,
};


