import { Table, Text } from "@mantine/core";

import { IconChevronRight } from "@tabler/icons-react";

import { Link } from "react-router-dom";

import type { ItemResponse } from "../types";

import classes from "./ItemsTable.module.css";

interface ItemsTableProps {
  items: ItemResponse[];
}

export default function ItemsTable({
  items,
}: ItemsTableProps) {

  return (
    <div className={classes.wrapper}>

      <Table
        className={classes.table}
        aria-label="Tasks"
        striped
        highlightOnHover
        verticalSpacing="md"
        horizontalSpacing="lg"
      >

        <Table.Thead>

          <Table.Tr>
            <Table.Th>ITEM</Table.Th>
            <Table.Th>TITLE</Table.Th>
            <Table.Th ta="center">COMMENTS</Table.Th>
            <Table.Th>OPEN</Table.Th>
          </Table.Tr>

        </Table.Thead>

        <Table.Tbody>

          {items.map((item) => {

            const itemCode =
              `${item.type.toUpperCase()}-${item.id}`;

            const itemPath =
              `/tasks/${item.type.toLowerCase()}/${item.id}`;

            return (

             <Table.Tr key={`${item.type}-${item.id}`}>

                <Table.Td>

                  <Link
                    to={itemPath}
                    state={{ item }}
                    className={classes.itemCode}
                    >
                    {itemCode}
                  </Link>

                </Table.Td>

                <Table.Td>

                 <Text
                    className={classes.itemTitle}
                    size="sm"
                  >
                    {item.title}
                  </Text>

                </Table.Td>

                <Table.Td
                  ta="center"
                  className={classes.commentCount}
                >
                  {item.commentCount}
                  <span className={classes.countLabel}>
                    {item.commentCount === 1 ? " comment" : " comments"}
                  </span>
                </Table.Td>

                <Table.Td>

                  <Link
                    to={itemPath}
                    state={{ item }}
                    className={classes.viewLink}
                    aria-label={`View discussion for ${itemCode}`}
                    >
                    View
                    <IconChevronRight size={15} />
                  </Link>

                </Table.Td>

              </Table.Tr>

            );
          })}

        </Table.Tbody>

      </Table>

    </div>
  );
}