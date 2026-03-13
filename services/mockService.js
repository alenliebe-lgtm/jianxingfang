
import { RequestStatus } from '../types.js';

export const CONSUMER_USER = {
    id: 'u1',
    name: '李普通',
    avatar: 'https://picsum.photos/seed/user1/64/64',
    role: 'user',
    status: 'active',
    joinDate: Date.now() - 15000000000
};

export const ARTISAN_USER = {
    id: 'a1',
    name: '林师傅',
    avatar: 'https://picsum.photos/seed/artisan1/64/64',
    role: 'artisan',
    status: 'active',
    joinDate: Date.now() - 30000000000
};

export const ADMIN_USER = {
    id: 'admin1',
    name: '陈艾力',
    avatar: 'https://ui-avatars.com/api/?name=Chen+Aili&background=0D8ABC&color=fff',
    role: 'admin',
    status: 'active',
    joinDate: Date.now() - 50000000000
};

let mockUsers = [
    CONSUMER_USER,
    ARTISAN_USER,
    { id: 'u2', name: '张文艺', avatar: 'https://picsum.photos/seed/user2/64/64', role: 'user', status: 'active', joinDate: Date.now() - 200000000 },
    { id: 'u3', name: '赵捣乱', avatar: 'https://picsum.photos/seed/user3/64/64', role: 'user', status: 'banned', joinDate: Date.now() - 50000000 },
    { id: 'a2', name: '皮具老张', avatar: 'https://ui-avatars.com/api/?name=Zhang&background=random', role: 'artisan', status: 'active', joinDate: Date.now() - 100000000 },
];

// 消息存储
const messageStore = {
    '20942': [
        {
            id: 'm1',
            senderId: 'a1',
            text: '您好！我看到了您关于定制陶瓷花瓶的需求。我很乐意帮您实现这个想法。',
            type: 'text',
            timestamp: Date.now() - 100000,
        },
        {
            id: 'm2',
            senderId: 'u1',
            text: '林师傅您好！谢谢您的联系。我很喜欢您之前的"秋意"系列作品。',
            type: 'text',
            timestamp: Date.now() - 80000,
        }
    ]
};

const mockRequests = [
    {
        id: '20942',
        description: '我需要定制一个高约30cm的陶瓷花瓶，希望是复古风格，釉色偏向于青色或深蓝色。用于放在客厅玄关，希望有独特的手工肌理感。',
        budgetMin: '800',
        budgetMax: '1200',
        deadline: '2023-12-31',
        referenceImages: [],
        status: 'communicating',
        createdAt: Date.now() - 100000000
    },
    {
        id: '20811',
        description: '银质雕刻戒指，需要刻上我和女朋友名字的首字母 "J&K"，风格要简约一些，戒圈不要太宽。',
        budgetMin: '300',
        budgetMax: '500',
        deadline: '2023-11-20',
        referenceImages: [],
        status: 'producing',
        createdAt: Date.now() - 200000000
    }
];

// Mock 商品数据
let mockProducts = [
    {
        id: 'p1',
        name: '手工粗陶咖啡杯套组',
        price: 298,
        images: [
            'https://images.unsplash.com/photo-1514228742587-6b1558fcca3d?auto=format&fit=crop&w=800&q=80',
            'https://images.unsplash.com/photo-1509042239860-f550ce710b93?auto=format&fit=crop&w=800&q=80'
        ],
        artisanId: 'a1',
        artisanName: '林师傅',
        artisanAvatar: 'https://picsum.photos/seed/artisan1/64/64',
        category: '陶瓷',
        material: ['粗陶', '原矿釉'],
        style: '日式朴素',
        description: '每一只杯子都由手工拉坯而成，保留了陶土天然的肌理感。',
        story: '这套杯子的灵感来源于秋日的落叶，采用本地高岭土，经过1280度高温还原烧制...',
        tags: ['手工', '咖啡具', '礼物'],
        rating: 4.8,
        reviewCount: 42,
        stock: 10,
        status: 'active',
        createdAt: Date.now(),
        reviews: [
            { id: 'r1', userId: 'u2', userName: '茶道爱好者', userAvatar: '', rating: 5, content: '手感非常好，釉色很温润！', date: '2023-10-01' }
        ]
    },
    {
        id: 'p2',
        name: '植鞣革手工剑桥包',
        price: 1280,
        images: [
            'https://images.unsplash.com/photo-1548036328-c9fa89d128fa?auto=format&fit=crop&w=800&q=80',
            'https://images.unsplash.com/photo-1553062407-98eeb64c6a62?auto=format&fit=crop&w=800&q=80'
        ],
        artisanId: 'a2',
        artisanName: '皮具老张',
        artisanAvatar: 'https://ui-avatars.com/api/?name=Zhang&background=random',
        category: '皮具',
        material: ['意大利植鞣革', '纯铜五金'],
        style: '英伦复古',
        description: '经典剑桥包版型，使用意大利进口植鞣革，随时间推移会变色变亮。',
        tags: ['包袋', '复古', '定制'],
        rating: 5.0,
        reviewCount: 15,
        stock: 3,
        status: 'active',
        createdAt: Date.now() - 100000000
    },
    {
        id: 'p3',
        name: '黑胡桃木整木砧板',
        price: 450,
        images: [
            'https://images.unsplash.com/photo-1624552184280-9e9631bbeee9?auto=format&fit=crop&w=800&q=80'
        ],
        artisanId: 'a3',
        artisanName: '木语工坊',
        artisanAvatar: 'https://ui-avatars.com/api/?name=Wood&background=random',
        category: '木作',
        material: ['北美黑胡桃'],
        style: '自然',
        description: '整木切割，无拼接无胶水，保留天然木纹。',
        tags: ['厨具', '实木'],
        rating: 4.6,
        reviewCount: 89,
        stock: 50,
        status: 'active',
        createdAt: Date.now() - 50000000
    },
    {
        id: 'p4',
        name: '纯银手工缠绕戒指',
        price: 220,
        images: [
            'https://images.unsplash.com/photo-1605100804763-247f67b3557e?auto=format&fit=crop&w=800&q=80'
        ],
        artisanId: 'a4',
        artisanName: 'SilverMoon',
        artisanAvatar: 'https://ui-avatars.com/api/?name=Silver&background=random',
        category: '首饰',
        material: ['925银'],
        style: '极简',
        description: '不规则缠绕设计，每一枚的纹理都独一无二。',
        tags: ['戒指', '饰品'],
        rating: 4.9,
        reviewCount: 120,
        stock: 20,
        status: 'active',
        createdAt: Date.now() - 200000
    }
];

let mockPendingArtisans = [
    { id: 'pa1', name: '王大锤', skills: '金属锻造', portfolio: 'https://images.unsplash.com/photo-1581091226825-a6a2a5aee158?auto=format&fit=crop&w=800&q=80', applyTime: Date.now() - 10000000 },
    { id: 'pa2', name: '苏绣娘', skills: '刺绣', portfolio: 'https://images.unsplash.com/photo-1610996886476-0d19b889375e?auto=format&fit=crop&w=800&q=80', applyTime: Date.now() - 5000000 },
];

let mockCart = [];
let mockOrders = [];
let mockCommunityPosts = [
    {
        id: 'post-1',
        artisanId: 'a1',
        authorName: '林师傅',
        authorAvatar: 'https://picsum.photos/seed/artisan1/64/64',
        type: 'dynamic',
        content: '今天的窑温控制得非常完美，新出炉的"雨过天青"色泽温润，太期待成品了！🔥 #陶瓷 #开窑 #匠人日常',
        images: ['https://picsum.photos/seed/ceramics1/400/300'],
        tags: ['陶瓷', '日常'],
        likes: 128,
        comments: 24,
        createdAt: Date.now() - 3600000 * 2,
        price: 0
    },
    {
        id: 'post-2',
        artisanId: 'a1',
        authorName: '林师傅',
        authorAvatar: 'https://picsum.photos/seed/artisan1/64/64',
        type: 'article',
        title: '【干货】新手陶艺拉坯的五个常见误区',
        content: '很多新手在刚接触拉坯时，容易在中心定位上花费大量时间...（付费阅读全文）',
        images: ['https://picsum.photos/seed/tutorial/400/300'],
        tags: ['教程', '陶艺入门'],
        likes: 342,
        comments: 56,
        createdAt: Date.now() - 86400000 * 3,
        price: 9.9
    }
];

const delay = (ms) => new Promise(resolve => setTimeout(resolve, ms));

export const MockService = {
    // 消息相关方法
    getMessages: async (requestId) => {
        await delay(300);
        return messageStore[requestId] || [];
    },

    sendMessage: async (requestId, text, senderId) => {
        await delay(300);
        const msg = {
            id: Date.now().toString(),
            senderId,
            text,
            type: 'text',
            timestamp: Date.now(),
        };
        if (!messageStore[requestId]) messageStore[requestId] = [];
        messageStore[requestId].push(msg);
        return msg;
    },

    sendImageMessage: async (requestId, imageFile, senderId) => {
        await delay(500);
        const msg = {
            id: Date.now().toString(),
            senderId,
            type: 'image',
            imageUrl: URL.createObjectURL(imageFile),
            timestamp: Date.now(),
        };
        if (!messageStore[requestId]) messageStore[requestId] = [];
        messageStore[requestId].push(msg);
        return msg;
    },

    sendProposal: async (requestId, senderId, proposalData) => {
        await delay(600);
        const msg = {
            id: Date.now().toString(),
            senderId,
            type: 'proposal',
            timestamp: Date.now(),
            proposal: {
                id: 'p-' + Date.now(),
                title: proposalData.title || '定制方案',
                description: proposalData.description || '',
                price: proposalData.price || 0,
                estimatedDays: proposalData.estimatedDays || 7,
                status: 'pending'
            }
        };
        if (!messageStore[requestId]) messageStore[requestId] = [];
        messageStore[requestId].push(msg);
        return msg;
    },

    updateProposalStatus: async (requestId, msgId, status) => {
        await delay(300);
        const messages = messageStore[requestId];
        if (!messages) return undefined;

        const msg = messages.find(m => m.id === msgId);
        if (msg && msg.proposal) {
            msg.proposal.status = status;
        }
        return msg;
    },

    getCustomRequests: async (role = 'consumer') => {
        await delay(600);
        let reqs = [...mockRequests];
        if (role === 'artisan') {
            return reqs.sort((a, b) => b.createdAt - a.createdAt);
        }
        return reqs.sort((a, b) => b.createdAt - a.createdAt);
    },

    getRequestById: async (id) => {
        await delay(200);
        return mockRequests.find(r => r.id === id);
    },

    submitCustomRequest: async (formData) => {
        await delay(1000);
        const newRequest = {
            ...formData,
            id: Math.floor(Math.random() * 10000 + 30000).toString(),
            status: 'communicating',
            createdAt: Date.now()
        };
        mockRequests.unshift(newRequest);
        messageStore[newRequest.id] = [];
        return { success: true, id: newRequest.id };
    },

    updateRequestStatus: async (id, status) => {
        await delay(300);
        const req = mockRequests.find(r => r.id === id);
        if (req) {
            req.status = status;
        }
    },

    // --- 商品相关方法 ---

    getProducts: async (filters) => {
        await delay(400);
        let filtered = mockProducts.filter(p => p.status === 'active');

        if (filters) {
            if (filters.category && filters.category !== '全部') {
                filtered = filtered.filter(p => p.category === filters.category);
            }
            if (filters.search) {
                const q = filters.search.toLowerCase();
                filtered = filtered.filter(p => p.name.toLowerCase().includes(q) || p.description.toLowerCase().includes(q) || p.tags.some(t => t.toLowerCase().includes(q)));
            }
            if (filters.minPrice !== undefined) {
                filtered = filtered.filter(p => p.price >= filters.minPrice);
            }
            if (filters.maxPrice !== undefined) {
                filtered = filtered.filter(p => p.price <= filters.maxPrice);
            }
        }
        return filtered;
    },

    getProductById: async (id) => {
        await delay(300);
        return mockProducts.find(p => p.id === id);
    },

    // 获取热门匠人
    getPopularArtisans: async () => {
        await delay(300);
        return [
            { id: 'a1', name: '林师傅', avatar: 'https://picsum.photos/seed/artisan1/64/64', title: '陶艺大师', skills: ['拉坯', '釉上彩'], followerCount: 3450 },
            { id: 'a2', name: '皮具老张', avatar: 'https://ui-avatars.com/api/?name=Zhang&background=random', title: '资深皮匠', skills: ['手工缝制', '雕花'], followerCount: 2100 },
            { id: 'a3', name: '木语工坊', avatar: 'https://ui-avatars.com/api/?name=Wood&background=random', title: '木作艺术家', skills: ['榫卯', '木雕'], followerCount: 1800 },
            { id: 'a4', name: 'SilverMoon', avatar: 'https://ui-avatars.com/api/?name=Silver&background=random', title: '独立首饰设计师', skills: ['金工', '镶嵌'], followerCount: 5600 },
        ];
    },

    getAllProductsAdmin: async () => {
        await delay(400);
        return [...mockProducts];
    },

    banProduct: async (productId) => {
        await delay(300);
        const p = mockProducts.find(p => p.id === productId);
        if (p) p.status = 'banned';
    },

    activateProduct: async (productId) => {
        await delay(300);
        const p = mockProducts.find(p => p.id === productId);
        if (p) p.status = 'active';
    },

    getCart: async () => {
        await delay(200);
        return [...mockCart];
    },

    addToCart: async (product) => {
        await delay(200);
        const existing = mockCart.find(item => item.product.id === product.id);
        if (existing) {
            existing.quantity += 1;
        } else {
            mockCart.push({ id: 'c-' + Date.now(), product, quantity: 1 });
        }
    },

    removeFromCart: async (itemId) => {
        await delay(200);
        mockCart = mockCart.filter(item => item.id !== itemId);
    },

    updateCartQuantity: async (itemId, delta) => {
        await delay(100);
        const item = mockCart.find(i => i.id === itemId);
        if (item) {
            item.quantity = Math.max(1, item.quantity + delta);
        }
    },

    createOrder: async () => {
        await delay(1000);
        const newOrder = {
            id: 'ord-' + Date.now(),
            items: mockCart.map(i => ({
                productId: i.product.id,
                name: i.product.name,
                price: i.product.price,
                quantity: i.quantity,
                image: i.product.images[0]
            })),
            totalAmount: mockCart.reduce((sum, i) => sum + i.product.price * i.quantity, 0),
            status: 'pending_payment',
            createdAt: Date.now(),
            logistics: { company: '', trackingNo: '', history: [] }
        };
        mockOrders.unshift(newOrder);
        mockCart = [];
        return newOrder;
    },

    getOrders: async (role = 'consumer') => {
        await delay(500);
        if (role === 'artisan') {
            return mockOrders.filter(o => o.items.some(i => i.productId === 'p1'));
        }
        return [...mockOrders];
    },

    payOrder: async (orderId) => {
        await delay(1500);
        const order = mockOrders.find(o => o.id === orderId);
        if (order) order.status = 'paid';
    },

    shipOrder: async (orderId) => {
        await delay(500);
        const order = mockOrders.find(o => o.id === orderId);
        if (order) {
            order.status = 'shipped';
            order.logistics = {
                company: '顺丰速运',
                trackingNo: 'SF' + Date.now(),
                history: [{ time: new Date().toLocaleString(), status: '揽件成功' }]
            };
        }
    },

    confirmOrder: async (orderId) => {
        await delay(500);
        const order = mockOrders.find(o => o.id === orderId);
        if (order) order.status = 'completed';
    },

    refundOrder: async (orderId) => {
        await delay(800);
        const order = mockOrders.find(o => o.id === orderId);
        if (order) order.status = 'refunded';
    },

    submitReview: async (orderId, rating, content) => {
        await delay(800);
        const order = mockOrders.find(o => o.id === orderId);
        if (order) {
            order.review = { rating, content, timestamp: Date.now() };
        }
    },

    getArtisanStats: async () => {
        await delay(500);
        return {
            totalEarnings: 12580,
            pendingOrders: 2,
            activeRequests: 3,
            views: 892,
            followerCount: 3450
        };
    },

    getCommunityPosts: async (artisanId) => {
        await delay(400);
        return mockCommunityPosts.filter(p => p.artisanId === artisanId).sort((a, b) => b.createdAt - a.createdAt);
    },

    publishPost: async (postData) => {
        await delay(800);
        const newPost = {
            id: 'post-' + Date.now(),
            artisanId: ARTISAN_USER.id,
            authorName: ARTISAN_USER.name,
            authorAvatar: ARTISAN_USER.avatar,
            type: postData.type || 'dynamic',
            title: postData.title,
            content: postData.content || '',
            images: postData.images || [],
            price: postData.price || 0,
            tags: postData.tags || [],
            likes: 0,
            comments: 0,
            createdAt: Date.now()
        };
        mockCommunityPosts.unshift(newPost);
        return newPost;
    },

    getAdminStats: async () => {
        await delay(600);
        return {
            totalGMV: 342980,
            totalUsers: 1205,
            activeArtisans: 48,
            totalOrders: 312,
            hotCategories: [
                { name: '陶瓷', value: 35 },
                { name: '皮具', value: 25 },
                { name: '木作', value: 20 },
                { name: '首饰', value: 15 },
                { name: '其他', value: 5 },
            ]
        };
    },

    getPendingArtisans: async () => {
        await delay(400);
        return [...mockPendingArtisans];
    },

    verifyArtisan: async (id, approved) => {
        await delay(500);
        mockPendingArtisans = mockPendingArtisans.filter(p => p.id !== id);
        console.log(`匠人 ${id} ${approved ? '已通过' : '已拒绝'}`);
    },

    getAllUsers: async () => {
        await delay(300);
        return [...mockUsers];
    },

    updateUserStatus: async (id, status) => {
        await delay(300);
        const u = mockUsers.find(u => u.id === id);
        if (u) u.status = status;
    }
};
