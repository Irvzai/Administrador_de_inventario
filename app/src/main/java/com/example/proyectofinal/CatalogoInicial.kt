package com.example.proyectofinal

internal data class ArticuloInicial(val codigo: String, val nombre: String, val centavos: Long, val stock: Long)

internal val catalogoInicial = listOf(
    ArticuloInicial("ANA-101", "Taza de cerámica", 8900, 24),
    ArticuloInicial("ANA-102", "Botella térmica", 24900, 12),
    ArticuloInicial("ANA-103", "Prensa francesa", 32900, 8),
    ArticuloInicial("ANA-104", "Tetera de vidrio", 27900, 9),
    ArticuloInicial("ANA-105", "Molinillo de café", 38900, 6),
    ArticuloInicial("ANA-106", "Cafetera italiana", 35900, 7),
    ArticuloInicial("ANA-107", "Báscula de cocina", 21900, 10),
    ArticuloInicial("ANA-108", "Reloj de arena", 11900, 11),
    ArticuloInicial("ANA-109", "Plato de postre", 6900, 32),
    ArticuloInicial("ANA-110", "Cuenco de cerámica", 9900, 18),
    ArticuloInicial("ANA-111", "Jarra de vidrio", 15900, 14),
    ArticuloInicial("ANA-112", "Vaso acanalado", 5500, 36),
    ArticuloInicial("ANA-113", "Colador de té", 4900, 20),
    ArticuloInicial("ANA-114", "Cuchara de madera", 3900, 22),
    ArticuloInicial("ANA-115", "Espátula de silicona", 6500, 17),
    ArticuloInicial("ANA-116", "Batidor de globo", 7900, 15),
    ArticuloInicial("ANA-117", "Tabla de bambú", 16900, 13),
    ArticuloInicial("ANA-118", "Salero de vidrio", 4500, 26),
    ArticuloInicial("ANA-119", "Azucarera de cerámica", 12900, 16),
    ArticuloInicial("ANA-120", "Servilletero de madera", 9500, 19)
)
